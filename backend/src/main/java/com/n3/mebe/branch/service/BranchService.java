package com.n3.mebe.branch.service;

import com.n3.mebe.branch.api.BranchCloseCheck;
import com.n3.mebe.branch.dto.BranchRequest;
import com.n3.mebe.branch.dto.BranchResponse;
import com.n3.mebe.branch.dto.StaffResponse;
import com.n3.mebe.branch.entity.Branch;
import com.n3.mebe.branch.entity.StaffBranch;
import com.n3.mebe.branch.api.BranchCreatedEvent;
import com.n3.mebe.branch.repository.IBranchRepository;
import com.n3.mebe.branch.repository.IStaffBranchRepository;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BranchService {

    private final IBranchRepository branchRepository;
    private final IStaffBranchRepository staffBranchRepository;
    private final List<BranchCloseCheck> closeChecks;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<BranchResponse> list() {
        Map<Integer, List<StaffResponse>> staff = staffBranchRepository.findAllStaff().stream().collect(
                Collectors.groupingBy(IStaffBranchRepository.Row::getBranchId,
                        Collectors.mapping(IStaffBranchRepository.Row::getStaff, Collectors.toList())));
        return branchRepository.findAllByOrderByBranchIdAsc().stream()
                .map(b -> toResponse(b, staff.getOrDefault(b.getBranchId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public List<StaffResponse> staffCandidates() {
        return staffBranchRepository.findCandidates();
    }

    /** Tạo cửa hàng, kèm một kho riêng (module inventory nghe {@link BranchCreatedEvent}). */
    @Transactional
    public BranchResponse create(BranchRequest request) {
        if (branchRepository.existsByCode(request.code())) throw new AppException(ErrorCode.BRANCH_CODE_EXIST);
        Branch branch = new Branch();
        apply(branch, request);
        branch.setCreatedAt(LocalDateTime.now(clock));
        branchRepository.save(branch);
        eventPublisher.publishEvent(new BranchCreatedEvent(branch.getBranchId(), branch.getCode(), branch.getName(),
                branch.getAddress()));
        return toResponse(branch, List.of());
    }

    @Transactional
    public BranchResponse update(int branchId, BranchRequest request) {
        Branch branch = require(branchId);
        if (!branch.getVersion().equals(request.version())) throw new AppException(ErrorCode.CONCURRENT_MODIFICATION);
        if (!branch.getCode().equals(request.code()) && branchRepository.existsByCode(request.code())) {
            throw new AppException(ErrorCode.BRANCH_CODE_EXIST);
        }
        if (branch.isActive() && !request.active()) closeChecks.forEach(c -> c.requireCanClose(branchId));
        apply(branch, request);
        branchRepository.saveAndFlush(branch);
        return toResponse(branch, staffOf(branchId));
    }

    /** Thay toàn bộ danh sách nhân viên của cửa hàng. */
    @Transactional
    public List<StaffResponse> setStaff(int branchId, Collection<Integer> userIds) {
        require(branchId);
        Set<Integer> wanted = new TreeSet<>(userIds);
        Set<Integer> allowed = staffBranchRepository.findCandidates().stream().map(StaffResponse::userId)
                .collect(Collectors.toSet());
        List<StaffBranch> current = staffBranchRepository.findByIdBranchId(branchId);
        current.forEach(s -> allowed.add(s.getId().getUserId())); // người đã gán trước đó thì được giữ
        if (!allowed.containsAll(wanted)) throw new AppException(ErrorCode.NO_USER_EXIST);

        staffBranchRepository.deleteAll(current.stream().filter(s -> !wanted.contains(s.getId().getUserId())).toList());
        current.forEach(s -> wanted.remove(s.getId().getUserId()));
        wanted.forEach(id -> staffBranchRepository.save(new StaffBranch(new StaffBranch.Key(id, branchId))));
        staffBranchRepository.flush();
        return staffOf(branchId);
    }

    private List<StaffResponse> staffOf(int branchId) {
        return staffBranchRepository.findAllStaff().stream().filter(r -> r.getBranchId() == branchId)
                .map(IStaffBranchRepository.Row::getStaff).toList();
    }

    private Branch require(int branchId) {
        return branchRepository.findById(branchId).orElseThrow(() -> new AppException(ErrorCode.BRANCH_NOT_FOUND));
    }

    private static void apply(Branch branch, BranchRequest request) {
        branch.setCode(request.code());
        branch.setName(request.name().trim());
        branch.setAddress(request.address());
        branch.setPhone(request.phone());
        branch.setActive(request.active());
    }

    private static BranchResponse toResponse(Branch b, List<StaffResponse> staff) {
        return new BranchResponse(b.getBranchId(), b.getCode(), b.getName(), b.getAddress(), b.getPhone(), b.isActive(),
                b.getVersion(), staff);
    }
}
