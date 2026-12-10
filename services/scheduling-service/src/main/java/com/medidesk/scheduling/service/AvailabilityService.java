package com.medidesk.scheduling.service;

import com.medidesk.common.enums.Role;
import com.medidesk.scheduling.client.AuthDoctorGateway;
import com.medidesk.scheduling.client.AuthDoctorResponse;
import com.medidesk.scheduling.dto.request.CreateAvailabilityRequest;
import com.medidesk.scheduling.dto.response.AvailabilityResponse;
import com.medidesk.scheduling.entity.DoctorAvailability;
import com.medidesk.scheduling.exception.BusinessValidationException;
import com.medidesk.scheduling.exception.DuplicateResourceException;
import com.medidesk.scheduling.exception.ResourceNotFoundException;
import com.medidesk.scheduling.repository.AvailabilityRepository;
import com.medidesk.scheduling.security.AuthenticatedUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AvailabilityService {

    private final AvailabilityRepository availabilityRepository;
    private final AuthDoctorGateway authDoctorGateway;

    public AvailabilityService(AvailabilityRepository availabilityRepository,
                               AuthDoctorGateway authDoctorGateway) {
        this.availabilityRepository = availabilityRepository;
        this.authDoctorGateway = authDoctorGateway;
    }

    @Transactional
    public AvailabilityResponse addAvailability(Long doctorId,
                                                CreateAvailabilityRequest request,
                                                AuthenticatedUser actor) {
        verifyDoctorOwnershipAndActive(doctorId, actor);

        if (!request.endTime().isAfter(request.startTime())) {
            throw new BusinessValidationException("End time must be after start time");
        }

        byte day = request.dayOfWeek().byteValue();
        List<DoctorAvailability> existing = availabilityRepository
                .findByDoctorIdAndDayOfWeekOrderByStartTimeAsc(doctorId, day);

        boolean overlaps = existing.stream().anyMatch(w ->
                request.startTime().isBefore(w.getEndTime())
                        && request.endTime().isAfter(w.getStartTime()));
        if (overlaps) {
            throw new DuplicateResourceException("Overlapping availability window already exists for this day");
        }

        DoctorAvailability entity = new DoctorAvailability();
        entity.setDoctorId(doctorId);
        entity.setDayOfWeek(day);
        entity.setStartTime(request.startTime());
        entity.setEndTime(request.endTime());
        entity.setSlotMinutes(request.slotMinutes());

        return toResponse(availabilityRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> getDoctorAvailability(Long doctorId) {
        return availabilityRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void deleteAvailability(Long doctorId, Long availabilityId, AuthenticatedUser actor) {
        verifyDoctorOwnership(doctorId, actor);
        DoctorAvailability availability = availabilityRepository.findById(availabilityId)
                .filter(a -> a.getDoctorId().equals(doctorId))
                .orElseThrow(() -> new ResourceNotFoundException("Availability entry not found"));
        availabilityRepository.delete(availability);
    }

    private AuthDoctorResponse verifyDoctorOwnership(Long doctorId, AuthenticatedUser actor) {
        AuthDoctorResponse doctor = authDoctorGateway.getDoctor(doctorId);
        if (actor.role() == Role.DOCTOR && !doctor.userId().equals(actor.userId())) {
            throw new AccessDeniedException("Doctors can only manage their own schedule");
        }
        return doctor;
    }

    private void verifyDoctorOwnershipAndActive(Long doctorId, AuthenticatedUser actor) {
        AuthDoctorResponse doctor = verifyDoctorOwnership(doctorId, actor);
        if (!doctor.active()) {
            throw new BusinessValidationException("Cannot configure availability for an inactive doctor");
        }
    }

    private AvailabilityResponse toResponse(DoctorAvailability entity) {
        return new AvailabilityResponse(
                entity.getId(),
                entity.getDoctorId(),
                entity.getDayOfWeek(),
                entity.getStartTime(),
                entity.getEndTime(),
                entity.getSlotMinutes()
        );
    }
}
