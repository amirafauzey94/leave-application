package com.leaveapp.repository;

import com.leaveapp.entity.LeaveEntitlement;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface LeaveEntitlementRepository extends JpaRepository<LeaveEntitlement, Long> {

    Optional<LeaveEntitlement> findByEmployeeIdAndLeaveTypeIdAndYear(Long employeeId, Long leaveTypeId, int year);

    @EntityGraph(attributePaths = "leaveType")
    List<LeaveEntitlement> findByEmployeeIdAndYear(Long employeeId, int year);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<LeaveEntitlement> findWithLockByEmployeeIdAndLeaveTypeIdAndYear(Long employeeId, Long leaveTypeId, int year);
}