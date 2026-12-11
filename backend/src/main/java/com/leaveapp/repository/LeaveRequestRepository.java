package com.leaveapp.repository;

import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface LeaveRequestRepository
        extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    @Query("select sum(r.days) from LeaveRequest r "
            + "where r.employee.id = :employeeId and r.leaveType.id = :leaveTypeId "
            + "and r.status in :statuses and r.startDate between :from and :to")

    BigDecimal sumDays(@Param("employeeId") Long employeeId,
                       @Param("leaveTypeId") Long leaveTypeId,
                       @Param("statuses") List<LeaveStatus> statuses,
                       @Param("from") LocalDate from,
                       @Param("to") LocalDate to);

    @Query("select count(r) from LeaveRequest r "
            + "where r.employee.id = :employeeId and r.status in :statuses "
            + "and r.startDate <= :endDate and r.endDate >= :startDate")

    long countOverlapping(@Param("employeeId") Long employeeId,
                          @Param("statuses") List<LeaveStatus> statuses,
                          @Param("startDate") LocalDate startDate,
                          @Param("endDate") LocalDate endDate);

    @Query("select count(r) from LeaveRequest r "
            + "where r.employee.manager.id = :managerId and r.status = :status")
    long countForManager(@Param("managerId") Long managerId,
                         @Param("status") LeaveStatus status);

    @Query("select count(distinct r.employee.id) from LeaveRequest r "
            + "where r.employee.manager.id = :managerId and r.status = :status "
            + "and r.startDate <= :to and r.endDate >= :from")
    long countStaffOnLeave(@Param("managerId") Long managerId,
                           @Param("status") LeaveStatus status,
                           @Param("from") LocalDate from,
                           @Param("to") LocalDate to);

    @EntityGraph(attributePaths = {"employee", "employee.manager", "leaveType", "decidedBy"})
    Page<LeaveRequest> findAll(Specification<LeaveRequest> spec, Pageable pageable);
}