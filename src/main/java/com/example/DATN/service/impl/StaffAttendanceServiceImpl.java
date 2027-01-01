package com.example.DATN.service.impl;

import com.example.DATN.entity.StaffAttendance;
import com.example.DATN.entity.User;
import com.example.DATN.exception.ResourceNotFoundException;
import com.example.DATN.repository.StaffAttendanceRepository;
import com.example.DATN.service.StaffAttendanceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
public class StaffAttendanceServiceImpl implements StaffAttendanceService {

    @Autowired
    private StaffAttendanceRepository attendanceRepository;

    private String normalizeShift(String shiftName) {
        if (StaffAttendance.SHIFT_MORNING.equalsIgnoreCase(shiftName)) return StaffAttendance.SHIFT_MORNING;
        if (StaffAttendance.SHIFT_AFTERNOON.equalsIgnoreCase(shiftName)) return StaffAttendance.SHIFT_AFTERNOON;
        if (StaffAttendance.SHIFT_EVENING.equalsIgnoreCase(shiftName)) return StaffAttendance.SHIFT_EVENING;
        return StaffAttendance.SHIFT_FULL;
    }

    private LocalTime shiftStart(String shift) {
        if (StaffAttendance.SHIFT_AFTERNOON.equals(shift)) return LocalTime.of(13, 0);
        if (StaffAttendance.SHIFT_EVENING.equals(shift)) return LocalTime.of(17, 30);
        return LocalTime.of(8, 0);
    }

    private LocalTime shiftEnd(String shift) {
        if (StaffAttendance.SHIFT_MORNING.equals(shift)) return LocalTime.of(12, 0);
        if (StaffAttendance.SHIFT_EVENING.equals(shift)) return LocalTime.of(21, 30);
        return LocalTime.of(17, 30);
    }

    private int expectedMinutes(String shift) {
        if (StaffAttendance.SHIFT_MORNING.equals(shift)) return 240;     // 4h
        if (StaffAttendance.SHIFT_AFTERNOON.equals(shift)) return 270;   // 4h30
        if (StaffAttendance.SHIFT_EVENING.equals(shift)) return 240;     // 4h
        return 510;                                                      // 8h30 hành chính
    }

    @Override
    @Transactional
    public StaffAttendance checkIn(User user, String shiftName, String note, String clientIp) {
        if (user == null || user.getUserID() == null) {
            throw new IllegalStateException("Không xác định được tài khoản nhân viên.");
        }
        LocalDate today = LocalDate.now();
        Optional<StaffAttendance> existing = attendanceRepository.findByUser_UserIDAndWorkDate(user.getUserID(), today);
        if (existing.isPresent()) {
            throw new IllegalStateException("Bạn đã chấm công vào ca hôm nay lúc "
                    + (existing.get().getCheckInTime() != null ? existing.get().getCheckInTime().toLocalTime().withNano(0) : "")
                    + " rồi!");
        }

        String shift = normalizeShift(shiftName);
        LocalDateTime now = LocalDateTime.now();
        LocalTime graceDeadline = shiftStart(shift).plusMinutes(15);

        StaffAttendance rec = new StaffAttendance();
        rec.setUser(user);
        rec.setWorkDate(today);
        rec.setShiftName(shift);
        rec.setCheckInTime(now);
        rec.setWorkedMinutes(0);
        rec.setStatus(now.toLocalTime().isAfter(graceDeadline)
                ? StaffAttendance.STATUS_LATE
                : StaffAttendance.STATUS_ON_TIME);
        rec.setNote(note != null && !note.trim().isEmpty() ? note.trim() : null);
        rec.setCheckInIp(clientIp != null && clientIp.length() > 64 ? clientIp.substring(0, 64) : clientIp);
        return attendanceRepository.save(rec);
    }

    @Override
    @Transactional
    public StaffAttendance checkOut(User user, String note) {
        if (user == null || user.getUserID() == null) {
            throw new IllegalStateException("Không xác định được tài khoản nhân viên.");
        }
        LocalDate today = LocalDate.now();
        StaffAttendance rec = attendanceRepository.findByUser_UserIDAndWorkDate(user.getUserID(), today)
                .orElseThrow(() -> new IllegalStateException("Bạn chưa chấm công vào ca hôm nay nên chưa thể chấm công ra về."));
        if (rec.getCheckOutTime() != null) {
            throw new IllegalStateException("Bạn đã chấm công ra về hôm nay rồi!");
        }

        LocalDateTime now = LocalDateTime.now();
        long mins = rec.getCheckInTime() != null
                ? Math.max(1L, Duration.between(rec.getCheckInTime(), now).toMinutes())
                : 1L;
        rec.setCheckOutTime(now);
        rec.setWorkedMinutes((int) Math.min(mins, 1440L));

        int stdMins = expectedMinutes(rec.getShiftName());
        if (rec.getWorkedMinutes() >= stdMins + 45) {
            rec.setStatus(StaffAttendance.STATUS_OVERTIME);
        } else if (now.toLocalTime().isBefore(shiftEnd(rec.getShiftName()).minusMinutes(15))
                && rec.getWorkedMinutes() < stdMins - 15) {
            rec.setStatus(StaffAttendance.STATUS_EARLY_LEAVE);
        }

        if (note != null && !note.trim().isEmpty()) {
            String existingNote = rec.getNote();
            String combined = (existingNote == null || existingNote.isBlank())
                    ? note.trim()
                    : (existingNote + " | Ra ca: " + note.trim());
            rec.setNote(combined.length() > 500 ? combined.substring(0, 500) : combined);
        }
        return attendanceRepository.save(rec);
    }

    @Override
    public Optional<StaffAttendance> getTodayRecord(Integer userId) {
        if (userId == null) return Optional.empty();
        return attendanceRepository.findByUser_UserIDAndWorkDate(userId, LocalDate.now());
    }

    @Override
    public List<StaffAttendance> getUserMonthlyRecords(Integer userId, YearMonth month) {
        YearMonth ym = month != null ? month : YearMonth.now();
        return attendanceRepository.findByUser_UserIDAndWorkDateBetweenOrderByWorkDateDesc(
                userId, ym.atDay(1), ym.atEndOfMonth());
    }

    @Override
    public List<StaffAttendance> getTeamMonthlyRecords(YearMonth month, Integer staffIdFilter) {
        YearMonth ym = month != null ? month : YearMonth.now();
        if (staffIdFilter != null) {
            return getUserMonthlyRecords(staffIdFilter, ym);
        }
        return attendanceRepository.findByWorkDateBetweenOrderByWorkDateDescCheckInTimeDesc(
                ym.atDay(1), ym.atEndOfMonth());
    }

    @Override
    public List<StaffAttendance> getTodayTeamRecords() {
        return attendanceRepository.findByWorkDateOrderByCheckInTimeDesc(LocalDate.now());
    }

    @Override
    public MonthlySummary computeSummary(List<StaffAttendance> records) {
        if (records == null || records.isEmpty()) {
            return new MonthlySummary(0, 0, 0, 0, 0, 0, 0, 0, "0g 00p");
        }
        int totalDays = records.size();
        int completedDays = 0;
        int workingNow = 0;
        int onTime = 0;
        int late = 0;
        int earlyLeave = 0;
        int overtime = 0;
        int totalMins = 0;

        for (StaffAttendance r : records) {
            if (r.isCheckedOut()) completedDays++;
            else if (LocalDate.now().equals(r.getWorkDate())) workingNow++;

            if (StaffAttendance.STATUS_LATE.equalsIgnoreCase(r.getStatus())) late++;
            else if (StaffAttendance.STATUS_EARLY_LEAVE.equalsIgnoreCase(r.getStatus())) earlyLeave++;
            else if (StaffAttendance.STATUS_OVERTIME.equalsIgnoreCase(r.getStatus())) overtime++;
            else onTime++;

            totalMins += (r.getWorkedMinutes() != null ? Math.max(0, r.getWorkedMinutes()) : 0);
        }

        int h = totalMins / 60;
        int m = totalMins % 60;
        String fmt = h + "g " + (m < 10 ? "0" + m : m) + "p";
        return new MonthlySummary(totalDays, completedDays, workingNow, onTime, late, earlyLeave, overtime, totalMins, fmt);
    }

    @Override
    @Transactional
    public StaffAttendance adminAdjust(Integer attendanceId, String shiftName, String status,
                                       String checkInHHmm, String checkOutHHmm, String note, String adminUsername) {
        StaffAttendance rec = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi chấm công #" + attendanceId));
        if (shiftName != null && !shiftName.isBlank()) {
            rec.setShiftName(normalizeShift(shiftName));
        }
        if (status != null && !status.isBlank()) {
            String s = status.trim().toUpperCase();
            if (List.of(StaffAttendance.STATUS_ON_TIME, StaffAttendance.STATUS_LATE,
                    StaffAttendance.STATUS_EARLY_LEAVE, StaffAttendance.STATUS_OVERTIME).contains(s)) {
                rec.setStatus(s);
            }
        }
        if (checkInHHmm != null && !checkInHHmm.isBlank()) {
            LocalTime t = LocalTime.parse(checkInHHmm.trim());
            rec.setCheckInTime(LocalDateTime.of(rec.getWorkDate(), t));
        }
        if (checkOutHHmm != null && !checkOutHHmm.isBlank()) {
            LocalTime t = LocalTime.parse(checkOutHHmm.trim());
            rec.setCheckOutTime(LocalDateTime.of(rec.getWorkDate(), t));
        }
        if (rec.getCheckInTime() != null && rec.getCheckOutTime() != null) {
            long mins = Duration.between(rec.getCheckInTime(), rec.getCheckOutTime()).toMinutes();
            rec.setWorkedMinutes((int) Math.max(0L, Math.min(mins, 1440L)));
        }
        if (note != null) {
            rec.setNote(note.trim().isEmpty() ? null : note.trim());
        }
        rec.setUpdatedBy(adminUsername != null ? adminUsername : "admin");
        return attendanceRepository.save(rec);
    }
}
