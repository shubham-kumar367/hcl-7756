package com.medidesk.auth.controller;

import com.medidesk.auth.dto.request.CreateReceptionistRequest;
import com.medidesk.auth.dto.request.UpdateReceptionistRequest;
import com.medidesk.auth.dto.response.ReceptionistResponse;
import com.medidesk.auth.service.ReceptionistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/receptionists")
@PreAuthorize("hasRole('ADMIN')")
public class ReceptionistController {

    private final ReceptionistService receptionistService;

    public ReceptionistController(ReceptionistService receptionistService) {
        this.receptionistService = receptionistService;
    }

    @GetMapping
    @Operation(summary = "List receptionists (Admin only)")
    public ResponseEntity<Page<ReceptionistResponse>> listReceptionists(
            @RequestParam(required = false) String query,
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(receptionistService.listReceptionists(query, pageable));
    }

    @PostMapping
    @Operation(summary = "Create a receptionist account (Admin only)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Receptionist created"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "403", description = "Admin role required"),
            @ApiResponse(responseCode = "409", description = "Email already registered")
    })
    public ResponseEntity<ReceptionistResponse> createReceptionist(
            @Valid @RequestBody CreateReceptionistRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receptionistService.createReceptionist(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update receptionist details or active flag (Admin only)")
    public ResponseEntity<ReceptionistResponse> updateReceptionist(
            @PathVariable Long id,
            @Valid @RequestBody UpdateReceptionistRequest request) {
        return ResponseEntity.ok(receptionistService.updateReceptionist(id, request));
    }
}
