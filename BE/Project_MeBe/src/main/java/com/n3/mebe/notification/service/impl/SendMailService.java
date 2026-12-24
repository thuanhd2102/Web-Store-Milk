package com.n3.mebe.notification.service.impl;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.auth.service.impl.OtpService;
import com.n3.mebe.notification.dto.GmailSendResponse;
import com.n3.mebe.order.entity.Order;
import com.n3.mebe.user.entity.User;
import com.n3.mebe.user.entity.UserStatus;
import com.n3.mebe.wishlist.entity.WishList;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.order.repository.IOrderDetailsRepository;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.notification.service.ISendMailService;
import com.n3.mebe.user.service.impl.UserService;
import com.n3.mebe.notification.constant.ConstEmail;
import com.n3.mebe.shared.util.DataUtils;
import jakarta.mail.MessagingException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class SendMailService implements ISendMailService {
    private final MailService mailService;

    private final IUserRepository iUserRepository;

    private final UserService userService;
    private final IOrderDetailsRepository orderDetailsRepository;

    private final StringRedisTemplate stringRedisTemplate;

    private final OtpService otpService;

    private final IOrderRepository orderRepository;

    // <editor-fold default state="collapsed" desc="create Send Email Forgot">
    @Override
    public boolean createSendEmailForgot(String email) {
        try {
            GmailSendResponse response = new GmailSendResponse();

            User user = userService.getUserByEmail(email);
            response.setTo(user.getEmail());
            response.setSubject(ConstEmail.SEND_MAIL_SUBJECT.CLIENT_REGISTER);

            String password = DataUtils.generateTempPwd(10);
            PasswordEncoder encoder = new BCryptPasswordEncoder();
            String encodedPassword = encoder.encode(password);
            user.setPassword(encodedPassword);
            user.setStatus(UserStatus.FORGOT_PASSWORD);
            iUserRepository.save(user);

            Map<String, Object> props = new HashMap<>();
            props.put("firstName", user.getFirstName());
            props.put("lastName", user.getLastName());
            props.put("username", user.getUsername());
            props.put("password", password);
            response.setProps(props);

            // Đánh dấu mật khẩu tạm của user này còn hạn (không lưu mật khẩu vào Redis)
            stringRedisTemplate.opsForValue().set(UserService.TEMP_PASSWORD_KEY + user.getUserId(), "1", 15, TimeUnit.MINUTES);


            mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.CLIENT_REGISTER);
            return true;
        } catch (MessagingException exp){
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="create Send Email Verify Order">
    @Override
    public boolean createSendEmailVerifyOrder(Order order) {
        try {
            GmailSendResponse response = new GmailSendResponse();


            response.setTo(order.getEmail());
            response.setSubject(ConstEmail.SEND_MAIL_SUBJECT.VERIFY_ORDER);


            Map<String, Object> props = new HashMap<>();
            props.put("firstName", order.getFirstName());
            props.put("lastName", order.getLastName());
            props.put("orderCode", order.getOrderCode());
            props.put("shipAddress", order.getShipAddress());

            props.put("orderDetails", orderDetailsRepository.findByOrderOrderId(order.getOrderId()));
            props.put("totalAmount",  order.getTotalAmount());
            response.setProps(props);

            mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.VERIFY_ORDER);
            return true;
        } catch (MessagingException exp) {
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="create Send Email WishLish Confirmation">
    @Override
    public boolean createSendEmailWishListConfirmation(User user, WishList wishList) {
        try {
            GmailSendResponse response = new GmailSendResponse();

            response.setTo(user.getEmail());
            response.setSubject(ConstEmail.SEND_MAIL_SUBJECT.COMFIRMED_WISHLIST);

            Map<String, Object> props = new HashMap<>();
            props.put("firstName", user.getFirstName());
            props.put("lastName", user.getLastName());
            props.put("email", user.getEmail());
            props.put("status", wishList.getStatus().getLabel());


            props.put("wishListId", wishList.getWishlistId());
            props.put("estimatedDate", wishList.getEstimatedDate());

            props.put("name",  wishList.getProduct().getName());
            props.put("img" , wishList.getProduct().getImages());

            props.put("quantity", wishList.getQuantity());

            props.put("totalAmount", wishList.getTotalAmount());
            response.setProps(props);

            mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.COMFIRMED_WISHLIST);
            return true;
        } catch (MessagingException exp) {
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="create Send Email WishLish Notifications">
    @Override
    public boolean createSendEmailWishListNotifications(WishList wishList) {
        try {
            GmailSendResponse response = new GmailSendResponse();

            response.setTo(wishList.getUser().getEmail());
            response.setSubject(ConstEmail.SEND_MAIL_SUBJECT.NOTIFICATION_WISHLIST);

            Map<String, Object> props = new HashMap<>();
            props.put("firstName", wishList.getUser().getFirstName());
            props.put("lastName", wishList.getUser().getLastName());
            props.put("email", wishList.getUser().getEmail());
            props.put("status", wishList.getStatus().getLabel());

            props.put("wishListId", wishList.getWishlistId());

            props.put("name",  wishList.getProduct().getName());
            props.put("img" , wishList.getProduct().getImages());
            props.put("price", wishList.getProduct().getPrice());
            props.put("quantity", wishList.getQuantity());

            props.put("totalAmount", wishList.getTotalAmount());
            response.setProps(props);

            mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.NOTIFICATION_WISHLIST);
            return true;
        } catch (MessagingException exp) {
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>

    // <editor-fold default state="collapsed" desc="send Otp Check Email Exist">
    @Override
    public boolean sendOtpCheckEmailExist(String email) {
        try {
            GmailSendResponse response = new GmailSendResponse();

            // ở đây là guest
            Order order = orderRepository.findFirstByEmailOrderByCreatedAtAsc(email);

            if(iUserRepository.existsByEmail(email)){
                throw new AppException(ErrorCode.EMAIL_HAVE_ACCOUNT);
            }

            if (order == null) {
                return false; // email chưa từng mua hàng
            }

            // OTP gồm 6 số, lưu Redis theo email
            String OTP = otpService.issue(email);

            // Chuẩn bị dòng tiêu đề email OTP
            String OTP_SEND = OTP + " " + ConstEmail.SEND_MAIL_SUBJECT.OTP_SEND;

            response.setTo(order.getEmail());
            response.setSubject(OTP_SEND);

            Map<String, Object> props = new HashMap<>();
            props.put("OTP", OTP);
            response.setProps(props);

            try {
                mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.OTP_SEND);
            } catch (MessagingException | RuntimeException e) {
                otpService.discard(email);
                throw e;
            }
            return true;
        } catch (MessagingException exp){
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>


    // <editor-fold default state="collapsed" desc="send Mail Create Success">
    @Override
    public boolean sendMailCreateSuccess(String email) {
        try {
            GmailSendResponse response = new GmailSendResponse();

            // lấy user đăng ký thành công ra
            User user = userService.getUserByEmail(email);

            if(user == null){
                throw new AppException(ErrorCode.NO_USER_EXIST);
            }
            response.setTo(user.getEmail());
            response.setSubject(ConstEmail.SEND_MAIL_SUBJECT.CREATE_USER_SUCCESS);

            Map<String, Object> props = new HashMap<>();
            props.put("firstName", user.getFirstName());
            props.put("lastName", user.getLastName());
            response.setProps(props);


            mailService.sendHtmlMail(response, ConstEmail.TEMPLATE_FILE_NAME.CREATE_USER_SUCCESS);
            return true;
        } catch (MessagingException exp){
            exp.printStackTrace();
        }
        return false;
    }// </editor-fold>


}
