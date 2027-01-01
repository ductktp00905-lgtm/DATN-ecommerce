package com.example.DATN.controller.admin;

import com.example.DATN.entity.StaffAttendance;
import com.example.DATN.entity.User;
import com.example.DATN.repository.UserRepository;
import com.example.DATN.service.StaffAttendanceService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
@RequestMapping("/admin/attendance")
public class AdminAttendanceController {

    @Autowired
    private StaffAttendanceService attendanceService;

    @Autowired
    private UserRepository userRepository;

    private User requireCurrentUser(Authentication auth) {
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy tài khoản hiện tại"));
    }

    private boolean isAdmin(Authentication auth) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private YearMonth parseMonth(String month) {
        if (month != null && !month.isBlank()) {
            try {
                return YearMonth.parse(month.trim());
            } catch (Exception ignored) {}
        }
        return YearMonth.now();
    }

    @GetMapping
    public String attendancePage(@RequestParam(required = false) String month,
                                 @RequestParam(required = false) Integer staffId,
                                 Authentication authentication,
                                 Model model) {
        User currentUser = requireCurrentUser(authentication);
        boolean admin = isAdmin(authentication);
        YearMonth ym = parseMonth(month);

        StaffAttendance todayRecord = admin ? null : attendanceService.getTodayRecord(currentUser.getUserID()).orElse(null);
        List<StaffAttendance> myRecords = admin ? List.of() : attendanceService.getUserMonthlyRecords(currentUser.getUserID(), ym);
        StaffAttendanceService.MonthlySummary mySummary = attendanceService.computeSummary(myRecords);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("isAdmin", admin);
        model.addAttribute("selectedMonth", ym.toString());
        model.addAttribute("selectedMonthLabel", String.format("%02d/%d", ym.getMonthValue(), ym.getYear()));
        model.addAttribute("todayRecord", todayRecord);
        model.addAttribute("myRecords", myRecords);
        model.addAttribute("mySummary", mySummary);

        if (admin) {
            List<User> staffList = userRepository.findByRoleInAndIsActiveTrueOrderByUserIDAsc(List.of("STAFF"));
            List<StaffAttendance> teamRecords = attendanceService.getTeamMonthlyRecords(ym, staffId);
            List<StaffAttendance> todayTeam = attendanceService.getTodayTeamRecords();
            long workingTodayCount = todayTeam.stream().filter(r -> !r.isCheckedOut()).count();

            model.addAttribute("staffList", staffList);
            model.addAttribute("selectedStaffId", staffId);
            model.addAttribute("teamRecords", teamRecords);
            model.addAttribute("teamSummary", attendanceService.computeSummary(teamRecords));
            model.addAttribute("todayTeamCount", todayTeam.size());
            model.addAttribute("workingTodayCount", workingTodayCount);
        }

        return "admin/attendance";
    }

    @PostMapping("/check-in")
    public String checkIn(@RequestParam(defaultValue = "HANH_CHINH") String shiftName,
                          @RequestParam(required = false) String note,
                          HttpServletRequest request,
                          Authentication authentication,
                          RedirectAttributes ra) {
        if (isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage",
                    "Tài khoản Quản trị viên (Chủ cửa hàng) chỉ theo dõi, hiệu chỉnh & xuất bảng chấm công — không thực hiện chấm công ca làm việc.");
            return "redirect:/admin/attendance";
        }
        try {
            User currentUser = requireCurrentUser(authentication);
            if ("ADMIN".equalsIgnoreCase(currentUser.getRole())) {
                ra.addFlashAttribute("errorMessage",
                        "Tài khoản Quản trị viên (Chủ cửa hàng) chỉ theo dõi, hiệu chỉnh & xuất bảng chấm công — không thực hiện chấm công ca làm việc.");
                return "redirect:/admin/attendance";
            }
            String ip = request != null ? request.getRemoteAddr() : "";
            StaffAttendance saved = attendanceService.checkIn(currentUser, shiftName, note, ip);
            String tStr = saved.getCheckInTime() != null
                    ? saved.getCheckInTime().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                    : "";
            ra.addFlashAttribute("successMessage",
                    "✓ Chấm công VÀO CA thành công lúc " + tStr + " (" + saved.getShiftLabel() + " · " + saved.getStatusLabel() + ")");
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/attendance";
    }

    @PostMapping("/check-out")
    public String checkOut(@RequestParam(required = false) String note,
                           Authentication authentication,
                           RedirectAttributes ra) {
        if (isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage",
                    "Tài khoản Quản trị viên (Chủ cửa hàng) chỉ theo dõi, hiệu chỉnh & xuất bảng chấm công — không thực hiện chấm công ca làm việc.");
            return "redirect:/admin/attendance";
        }
        try {
            User currentUser = requireCurrentUser(authentication);
            if ("ADMIN".equalsIgnoreCase(currentUser.getRole())) {
                ra.addFlashAttribute("errorMessage",
                        "Tài khoản Quản trị viên (Chủ cửa hàng) chỉ theo dõi, hiệu chỉnh & xuất bảng chấm công — không thực hiện chấm công ca làm việc.");
                return "redirect:/admin/attendance";
            }
            StaffAttendance saved = attendanceService.checkOut(currentUser, note);
            String tStr = saved.getCheckOutTime() != null
                    ? saved.getCheckOutTime().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                    : "";
            ra.addFlashAttribute("successMessage",
                    "✓ Chấm công RA VỀ thành công lúc " + tStr + " — Tổng thời gian làm việc: " + saved.getFormattedWorkedDuration());
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/attendance";
    }

    @PostMapping("/admin-adjust/{id}")
    public String adminAdjust(@PathVariable Integer id,
                              @RequestParam(required = false) String shiftName,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String checkInHHmm,
                              @RequestParam(required = false) String checkOutHHmm,
                              @RequestParam(required = false) String note,
                              @RequestParam(required = false) String month,
                              Authentication authentication,
                              RedirectAttributes ra) {
        if (!isAdmin(authentication)) {
            ra.addFlashAttribute("errorMessage", "Chỉ Quản trị viên (ADMIN) mới có quyền hiệu chỉnh bảng chấm công.");
            return "redirect:/admin/attendance";
        }
        try {
            attendanceService.adminAdjust(id, shiftName, status, checkInHHmm, checkOutHHmm, note, authentication.getName());
            ra.addFlashAttribute("successMessage", "Đã cập nhật bản ghi chấm công #" + id);
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Không cập nhật được bản ghi: " + e.getMessage());
        }
        return "redirect:/admin/attendance" + (month != null && !month.isBlank() ? "?month=" + month : "");
    }

    @GetMapping("/export-csv")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) String month,
                                            @RequestParam(required = false) Integer staffId,
                                            Authentication authentication) {
        if (!isAdmin(authentication)) {
            return ResponseEntity.status(403).build();
        }
        YearMonth ym = parseMonth(month);
        List<StaffAttendance> rows = attendanceService.getTeamMonthlyRecords(ym, staffId);
        DateTimeFormatter dFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter tFmt = DateTimeFormatter.ofPattern("HH:mm:ss");

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM cho Excel đọc chuẩn tiếng Việt
        sb.append("MaChamCong,Ngay,NhanVien,TaiKhoan,VaiTro,CaLamViec,GioVao,GioRa,SoPhutLam,ThoiGianLam,TrangThai,GhiChu\n");
        for (StaffAttendance r : rows) {
            String fullName = r.getUser() != null && r.getUser().getFullName() != null ? r.getUser().getFullName() : "";
            String username = r.getUser() != null ? r.getUser().getUsername() : "";
            String role = r.getUser() != null ? r.getUser().getRole() : "";
            sb.append(r.getAttendanceID()).append(',')
              .append(r.getWorkDate() != null ? r.getWorkDate().format(dFmt) : "").append(',')
              .append(csvEscape(fullName)).append(',')
              .append(csvEscape(username)).append(',')
              .append(csvEscape(role)).append(',')
              .append(csvEscape(r.getShiftLabel())).append(',')
              .append(r.getCheckInTime() != null ? r.getCheckInTime().format(tFmt) : "").append(',')
              .append(r.getCheckOutTime() != null ? r.getCheckOutTime().format(tFmt) : "").append(',')
              .append(r.getWorkedMinutes() != null ? r.getWorkedMinutes() : 0).append(',')
              .append(csvEscape(r.getFormattedWorkedDuration())).append(',')
              .append(csvEscape(r.getStatusLabel())).append(',')
              .append(csvEscape(r.getNote() != null ? r.getNote() : "")).append('\n');
        }

        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bang-cham-cong-" + ym + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    private String csvEscape(String s) {
        if (s == null) return "";
        String cleaned = s.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ");
        return "\"" + cleaned + "\"";
    }
}
