package com.n3.mebe.branch.controller;

import com.n3.mebe.branch.dto.BranchRequest;
import com.n3.mebe.branch.dto.BranchResponse;
import com.n3.mebe.branch.dto.BranchStaffRequest;
import com.n3.mebe.branch.dto.StaffResponse;
import com.n3.mebe.branch.service.BranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/branches")
@PreAuthorize("hasAuthority('branch:manage')")
@RequiredArgsConstructor
public class BranchController {

    private final BranchService branchService;

    @GetMapping
    public List<BranchResponse> list() {
        return branchService.list();
    }

    @GetMapping("/staff-candidates")
    public List<StaffResponse> staffCandidates() {
        return branchService.staffCandidates();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BranchResponse create(@Valid @RequestBody BranchRequest request) {
        return branchService.create(request);
    }

    @PutMapping("/{branchId}")
    public BranchResponse update(@PathVariable int branchId, @Valid @RequestBody BranchRequest request) {
        return branchService.update(branchId, request);
    }

    @PutMapping("/{branchId}/staff")
    public List<StaffResponse> setStaff(@PathVariable int branchId, @Valid @RequestBody BranchStaffRequest request) {
        return branchService.setStaff(branchId, request.userIds());
    }
}
