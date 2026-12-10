package com.medidesk.scheduling.repository;

import com.medidesk.scheduling.entity.DoctorLeave;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface LeaveRepository extends JpaRepository<DoctorLeave, Long> {

    List<DoctorLeave> findByDoctorIdOrderByLeaveDateAsc(Long doctorId);

    boolean existsByDoctorIdAndLeaveDate(Long doctorId, LocalDate leaveDate);
}
