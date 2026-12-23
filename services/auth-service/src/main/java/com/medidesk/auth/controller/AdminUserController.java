package com.medidesk.auth.controller;

import com.medidesk.auth.dto.request.UpdateUserStatusRequest;
import com.medidesk.auth.dto.response.UserProfileResponse;
import com.medidesk.auth.security.AuthenticatedUser;
import com.medidesk.auth.service.AdminUserService;
import com.medidesk.common.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @Operation(summary = "List all users with optional role, active status, and text filters (Admin only)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paged list of clinic users"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Admin role required")
    })
    public ResponseEntity<Page<UserProfileResponse>> listUsers(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String query,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(adminUserService.listUsers(role, active, query, pageable));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a user account (Admin only)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User status updated"),
            @ApiResponse(responseCode = "400", description = "Validation error or self-deactivation attempted"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Admin role required"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<UserProfileResponse> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser principal) {
        Long actorUserId = principal != null ? principal.userId() : null;
        return ResponseEntity.ok(adminUserService.updateUserStatus(id, request.active(), actorUserId));
    }
}
