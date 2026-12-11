package com.leaveapp.service.leave;

import com.leaveapp.entity.PublicHoliday;
import com.leaveapp.enums.DayPart;
import com.leaveapp.exception.BusinessException;
import com.leaveapp.repository.PublicHolidayRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class WorkingDayService {

    private static final BigDecimal HALF = new BigDecimal("0.5");

    private final PublicHolidayRepository publicHolidayRepository;

    public WorkingDayService(PublicHolidayRepository publicHolidayRepository) {
        this.publicHolidayRepository = publicHolidayRepository;
    }

    public BigDecimal calculateDays(LocalDate startDate, LocalDate endDate, DayPart dayPart) {
        validate(startDate, endDate, dayPart);

        LocalDate from = LocalDate.of(startDate.getYear(), 1, 1);
        LocalDate to = LocalDate.of(endDate.getYear(), 12, 31);

        Set<LocalDate> holidays = publicHolidayRepository.findByHolidayDateBetween(from, to).stream()
                .map(PublicHoliday::getHolidayDate)
                .collect(Collectors.toSet());

        for (int year = startDate.getYear(); year <= endDate.getYear(); year++) {
            if (!hasHolidayInYear(holidays, year)) {
                throw new BusinessException("No public holiday data for year " + year);
            }
        }

        return countWorkingDays(startDate, endDate, dayPart, holidays);
    }

    public BigDecimal countWorkingDays(LocalDate startDate, LocalDate endDate,
                                       DayPart dayPart, Set<LocalDate> publicHolidays) {
        validate(startDate, endDate, dayPart);

        Set<LocalDate> holidays = (publicHolidays == null) ? Set.of() : publicHolidays;

        int workingDays = 0;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            if (isWorkingDay(date, holidays)) {
                workingDays++;
            }
        }

        BigDecimal days = BigDecimal.valueOf(workingDays).setScale(1);
        if (dayPart != DayPart.FULL) {
            days = days.multiply(HALF).setScale(1);
        }
        return days;
    }

    private void validate(LocalDate startDate, LocalDate endDate, DayPart dayPart) {
        if (startDate == null || endDate == null || dayPart == null) {
            throw new BusinessException("Start date, end date and day part are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new BusinessException("End date cannot be before start date");
        }
        if (dayPart != DayPart.FULL && !startDate.equals(endDate)) {
            throw new BusinessException("A half-day request must be for a single day");
        }
    }

    private boolean isWorkingDay(LocalDate date, Set<LocalDate> holidays) {
        DayOfWeek day = date.getDayOfWeek();
        boolean weekend = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY);
        return !weekend && !holidays.contains(date);
    }

    private boolean hasHolidayInYear(Set<LocalDate> holidays, int year) {
        return holidays.stream().anyMatch(date -> date.getYear() == year);
    }
}
