package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.dto.request.CreateLeaveRequest;
import com.medidesk.scheduling.dto.response.LeaveResponse;
import com.medidesk.scheduling.entity.DoctorLeave;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.repository.LeaveRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class LeaveService {

    private final LeaveRepository leaveRepository;
    private final AuthDoctorGateway authDoctorGateway;
    private final Clock clock;

    public LeaveService(LeaveRepository leaveRepository,
                        AuthDoctorGateway authDoctorGateway,
                        Clock clock) {
        this.leaveRepository = leaveRepository;
        this.authDoctorGateway = authDoctorGateway;
        this.clock = clock;
    }

    @Transactional
    public LeaveResponse addLeave(Long doctorId, CreateLeaveRequest request, AuthenticatedUser actor) {
        verifyDoctorOwnership(doctorId, actor);

        if (request.leaveDate().isBefore(LocalDate.now(clock))) {
            throw new BusinessValidationException("Leave date cannot be in the past");
        }

        if (leaveRepository.existsByDoctorIdAndLeaveDate(doctorId, request.leaveDate())) {
            throw new DuplicateResourceException("Leave is already marked for " + request.leaveDate());
        }

        DoctorLeave leave = new DoctorLeave();
        leave.setDoctorId(doctorId);
        leave.setLeaveDate(request.leaveDate());
        leave.setReason(trimToNull(request.reason()));

        return toResponse(leaveRepository.save(leave));
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> getDoctorLeaves(Long doctorId) {
        return leaveRepository.findByDoctorIdOrderByLeaveDateAsc(doctorId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void deleteLeave(Long doctorId, Long leaveId, AuthenticatedUser actor) {
        verifyDoctorOwnership(doctorId, actor);
        DoctorLeave leave = leaveRepository.findById(leaveId)
                .filter(l -> l.getDoctorId().equals(doctorId))
                .orElseThrow(() -> new ResourceNotFoundException("Leave entry not found"));
        leaveRepository.delete(leave);
    }

    private void verifyDoctorOwnership(Long doctorId, AuthenticatedUser actor) {
        AuthDoctorResponse doctor = authDoctorGateway.getDoctor(doctorId);
        if (actor.role() == Role.DOCTOR && !doctor.userId().equals(actor.userId())) {
            throw new AccessDeniedException("Doctors can only manage their own leave days");
        }
    }

    private LeaveResponse toResponse(DoctorLeave leave) {
        return new LeaveResponse(
                leave.getId(),
                leave.getDoctorId(),
                leave.getLeaveDate(),
                leave.getReason()
        );
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
