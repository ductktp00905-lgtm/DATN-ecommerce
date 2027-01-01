package com.example.DATN.repository;

import com.example.DATN.entity.StaffAttendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StaffAttendanceRepository extends JpaRepository<StaffAttendance, Integer> {
    Optional<StaffAttendance> findByUser_UserIDAndWorkDate(Integer userId, LocalDate workDate);
    List<StaffAttendance> findByUser_UserIDAndWorkDateBetweenOrderByWorkDateDesc(Integer userId, LocalDate start, LocalDate end);
    List<StaffAttendance> findByWorkDateBetweenOrderByWorkDateDescCheckInTimeDesc(LocalDate start, LocalDate end);
    List<StaffAttendance> findByWorkDateOrderByCheckInTimeDesc(LocalDate workDate);
}
