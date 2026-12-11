package com.leaveapp.repository.specification;

import com.leaveapp.entity.LeaveRequest;
import com.leaveapp.enums.LeaveStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

public final class LeaveRequestSpecifications {

    private static final int MAX_SEARCH_LENGTH = 100;

    private LeaveRequestSpecifications() {
    }

    public static Specification<LeaveRequest> byEmployee(Long employeeId) {
        return (root, query, cb) -> cb.equal(root.get("employee").get("id"), employeeId);
    }

    public static Specification<LeaveRequest> byDirectManager(Long managerId) {
        return (root, query, cb) -> cb.equal(root.get("employee").get("manager").get("id"), managerId);
    }

    public static Specification<LeaveRequest> applyLeaveFilters(Specification<LeaveRequest> base,
                                                                LeaveStatus status,
                                                                String leaveTypeCode,
                                                                String search,
                                                                boolean searchEmployeeName) {
        Specification<LeaveRequest> spec = base;

        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }

        if (leaveTypeCode != null && !leaveTypeCode.isBlank()) {
            String code = leaveTypeCode.trim().toUpperCase();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("leaveType").get("code"), code));
        }

        if (search != null && !search.isBlank()) {
            String term = search.trim();
            if (term.length() > MAX_SEARCH_LENGTH) {
                term = term.substring(0, MAX_SEARCH_LENGTH);
            }
            spec = spec.and(reasonOrNameContains(term, searchEmployeeName));
        }

        return spec;
    }

    private static Specification<LeaveRequest> reasonOrNameContains(String text, boolean includeEmployeeName) {
        String pattern = "%" + escapeLike(text.toLowerCase()) + "%";
        return (root, query, cb) -> {
            Predicate reasonMatch = cb.like(cb.lower(root.<String>get("reason")), pattern, '\\');
            if (!includeEmployeeName) {
                return reasonMatch;
            }
            Predicate nameMatch = cb.like(cb.lower(root.get("employee").<String>get("name")), pattern, '\\');
            return cb.or(reasonMatch, nameMatch);
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}