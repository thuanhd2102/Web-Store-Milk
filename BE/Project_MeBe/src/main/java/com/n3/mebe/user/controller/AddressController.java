package com.n3.mebe.user.controller;

import org.springframework.security.access.prepost.PreAuthorize;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.user.dto.request.CreateAddressRequest;
import com.n3.mebe.user.dto.request.UpdateAddressRequest;
import com.n3.mebe.user.dto.request.UserCreateRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.user.dto.response.AddressResponse;
import com.n3.mebe.user.entity.Address;
import com.n3.mebe.user.service.IAddressService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AddressController {

    private final IAddressService addressSerivce;

    /**
     * Request from client
     *
     */

    @PreAuthorize("@access.isSelfOr(#userId, 'address:manage:all')")
    @PostMapping({"/api/v1/users/{userId}/addresses", "/address/create/{userId}"})
    ResponseEntity<ResponseData> createAddress(
            @Valid @RequestBody CreateAddressRequest request,
            @PathVariable("userId") int userId) {
        boolean check = addressSerivce.createAddress(userId, request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Address created successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Address creation failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("@access.can('address:manage', 'address', #addressId)")
    @PutMapping({"/api/v1/addresses/{id}", "/address/update/{id}"})
    ResponseEntity<ResponseData> updateAddress(@Valid @RequestBody UpdateAddressRequest request,
            @PathVariable("id") int addressId) {
        boolean check = addressSerivce.updateAddress(addressId, request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Address update successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Address update failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("@access.can('address:manage', 'address', #addressId)")
    @PutMapping({"/api/v1/addresses/{id}/default", "/address/update/default/{id}"})
    ResponseEntity<ResponseData> updateDef(@PathVariable("id") int addressId, @RequestParam boolean defaultValue) {
        boolean check = addressSerivce.updateDefault(addressId, defaultValue);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Set default successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Set default failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PreAuthorize("@access.can('address:manage', 'address', #addressId)")
    @DeleteMapping({"/api/v1/addresses/{id}", "/address/delete/{id}"})
    ResponseEntity<ResponseData> deleteAddress(@PathVariable("id") int addressId) {
        addressSerivce.deleteAddress(addressId);
        ResponseData responseData = new ResponseData();
        responseData.setDescription("Address delete successfully");
        responseData.setSuccess(true);
        responseData.setStatus(200);
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    /**
     * Response to client
     *
     */

    // Response address by user ID
    @PreAuthorize("@access.isSelfOr(#id, 'user:read:all')")
    @GetMapping({"/api/v1/users/{userId}/addresses", "/address/list/{userId}"})
    List<AddressResponse> getAddressByUserId(@PathVariable("userId") int id) {
        return addressSerivce.getAddressesUser(id);
    }
}
