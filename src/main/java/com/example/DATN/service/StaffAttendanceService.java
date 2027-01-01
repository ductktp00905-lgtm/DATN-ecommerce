package com.example.DATN.service;

import com.example.DATN.entity.StaffAttendance;
import com.example.DATN.entity.User;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface StaffAttendanceService {

    record MonthlySummary(
            int totalDays,
            int completedDays,
            int workingNowCount,
            int onTimeDays,
            int lateDays,
            int earlyLeaveDays,
            int overtimeDays,
            int totalWorkedMinutes,
            String formattedTotalHours
    ) {}

    StaffAttendance checkIn(User user, String shiftName, String note, String clientIp);

    StaffAttendance checkOut(User user, String note);

    Optional<StaffAttendance> getTodayRecord(Integer userId);

    List<StaffAttendance> getUserMonthlyRecords(Integer userId, YearMonth month);

    List<StaffAttendance> getTeamMonthlyRecords(YearMonth month, Integer staffIdFilter);

    List<StaffAttendance> getTodayTeamRecords();

    MonthlySummary computeSummary(List<StaffAttendance> records);

    StaffAttendance adminAdjust(Integer attendanceId, String shiftName, String status,
                                String checkInHHmm, String checkOutHHmm, String note, String adminUsername);
}
