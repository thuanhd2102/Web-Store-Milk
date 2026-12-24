## **1. Introduction**

&nbsp;&nbsp;&nbsp;&nbsp;**1.1 Project information**<br>
&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;•	Project name: Me&Be Online Shop<br>
&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;•	Software type: Web application.

&nbsp;&nbsp;&nbsp;&nbsp;**1.2 Project overview**<br>
&nbsp;&nbsp;&nbsp;&nbsp;The Me&Be Online Shop project aims to create a comprehensive and user-friendly e-commerce platform dedicated to providing a wide range of products for mothers and babies. Our goal is to become the go-to online destination for parents seeking high-quality milk, diapers, baby essentials, and maternity wear. The website will cater to both registered members and guest shoppers, offering a seamless shopping experience and exceptional customer service.

&nbsp;&nbsp;&nbsp;&nbsp;**1.3 Purpose**<br>
&nbsp;&nbsp;&nbsp;&nbsp;The purpose of the Me&Be Online Shop project is to create an innovative and user-centric e-commerce platform that caters specifically to the needs of mothers and babies. Our mission is to provide a comprehensive, convenient, and trustworthy shopping experience where parents can find a diverse selection of high-quality products including milk, diapers, baby essentials, and maternity wear.

&nbsp;&nbsp;&nbsp;&nbsp;**1.4 Project Scope**<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Design and Development: Creation of the website, including front-end and back-end development, ensuring a responsive and user-friendly interface.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• User Roles and Permissions: Define and implement roles for Admin, Staff, Member, and Guest, with specific permissions for each.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Payment Integration: Integration with major payment gateways to facilitate secure and efficient transactions.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Security Features: Implement SSL encryption, secure login mechanisms, and compliance with PCI DSS standards for payment security.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Customer Engagement Features: Develop features such as personalized product recommendations, member-exclusive deals, and a newsletter subscription.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Testing and Quality Assurance: Conduct thorough testing, including functional, performance, and security testing, to ensure the website meets all requirements and standards.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Deployment and Maintenance: Deploy the website on a reliable hosting platform and provide ongoing maintenance and support.

&nbsp;&nbsp;&nbsp;&nbsp;**1.5 Definitions, Acronyms, and Abbreviations**<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Admin: System administrator with full control over the website.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Staff: Employees who manage products and orders.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Member: Registered customers who can make purchases and track orders.<br>
&nbsp;&nbsp;&nbsp;&nbsp;• Guest: Unregistered visitors who can browse products and make purchases.

&nbsp;&nbsp;&nbsp;&nbsp;**1.6 Member in project**
   |        Name         |       Role      |   Student ID   |      Sprint 1       |               Sprint 2             |      Sprint 3      |      Sprint 4      |
   |---------------------|-----------------|----------------|---------------------|------------------------------------|--------------------|--------------------|
   |Đặng Lê Hoàng Phúc   |      Leader     |    SE171826    |UC-34:Create Address |UC-06: Update Account |UC-22: Tracks Order<br> UC-24: Update Order |UC-35: Update Address<br> UC-36: Delete Address |                       
   |Huỳnh Minh Phước     |      Member     |    SE171830    |UC-16: Add to Cart   |UC-04: Forgot Password |UC-19: View Cart |UC-09: Edit Profile |
   |Hứa Đình Thuận       |      Member     |    SE171787    |UC-01: Login        |Whislist                                    |                    |                    |
   |Nguyễn Chí Thành     |      Member     |    SE171820    |UC-03: Register     |                                    |                    |                    |
   |Nguyễn Trường Phi Vũ |      Member     |    SE171728    |UC-10: Create Product |UC-02: Logout<br> UC-05: Change Password<br> |UC-23: Views Order |                    |
   |Lâm Xuân Thái        |      Member     |    SE171890    |UC-17: Edit Profile |                                    |                    |                    |
   
## **2. Use case**

**UC-01: Register**<br>
**UC-02: Log-in**<br>
**UC-03: Forgot Password**<br>
**UC-04: Change Password**<br>
**UC-05: Manage Personal Information**<br>

**UC-06: Create Address**<br>
**UC-07: Update Address**<br>
**UC-08: Delete Address**<br>

**UC-09: Add Products**<br>
**UC-10: Filter Search Option**<br>
**UC-11: Sort Product**<br>
**UC-12: Delete Product**<br>
**UC-13: Search Products**<br>
**UC-14:	Update Product**<br>
**UC-15:	View Product Detail**<br>

**UC-16:	Add Products to Wishlist**<br>
**UC-17: Remove Products From Wishlist**<br>
**UC-18:	View Wishlist**<br>

**UC-19:	Add Products to Cart**<br>
**UC-20:Remove Products From Cart**<br>
**UC-21: View Cart**<br>

**UC-22: Order**<br>
**UC-23: Cancel Orders**<br>
**UC-24: View Orders Details**<br>
**UC-25: View Orders History**<br>
**UC-26: View All Products**<br>
**UC-27: View All Orders**<br>
**UC-28: View All Account**<br>
**UC-28:View Dashboard**<br>
  


# Web-Store-Milk

## Database và Redis cho máy dev

Cả hai nằm trong nhóm `me-be` trên Docker Desktop, bật/tắt chung một nút. Hoặc dùng lệnh:

```
docker compose -f docker-compose.dev.yml --env-file BE/Project_MeBe/.env up -d --wait
docker compose -f docker-compose.dev.yml --env-file BE/Project_MeBe/.env stop
```
