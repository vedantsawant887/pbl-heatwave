package com.heatwave.repository;

import com.heatwave.model.PlannerEntry;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PlannerRepository {

    private final JdbcTemplate jdbcTemplate;

    public PlannerRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<PlannerEntry> rowMapper = (rs, rowNum) -> {
        PlannerEntry entry = new PlannerEntry();
        entry.setPlanId(rs.getLong("plan_id"));
        entry.setUserId(rs.getLong("user_id"));
        entry.setActivity(rs.getString("activity"));

        Date planDate = rs.getDate("plan_date");
        if (planDate != null) {
            entry.setPlanDate(planDate.toLocalDate());
        }

        Time startTime = rs.getTime("start_time");
        if (startTime != null) {
            entry.setStartTime(startTime.toLocalTime());
        }

        entry.setDurationHours(rs.getInt("duration_hours"));
        entry.setCity(rs.getString("city"));
        entry.setLatitude(rs.getBigDecimal("latitude"));
        entry.setLongitude(rs.getBigDecimal("longitude"));

        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            entry.setCreatedAt(createdAt.toLocalDateTime());
        }
        return entry;
    };

    public List<PlannerEntry> findByUserId(Long userId) {
        String sql = "SELECT plan_id, user_id, activity, plan_date, start_time, duration_hours, city, latitude, longitude, created_at " +
                "FROM planner_entries WHERE user_id = ? ORDER BY plan_date ASC, start_time ASC";
        return jdbcTemplate.query(sql, rowMapper, userId);
    }

    public Optional<PlannerEntry> findByIdAndUserId(Long planId, Long userId) {
        String sql = "SELECT plan_id, user_id, activity, plan_date, start_time, duration_hours, city, latitude, longitude, created_at " +
                "FROM planner_entries WHERE plan_id = ? AND user_id = ?";
        try {
            PlannerEntry entry = jdbcTemplate.queryForObject(sql, rowMapper, planId, userId);
            return Optional.ofNullable(entry);
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public PlannerEntry create(PlannerEntry entry) {
        String sql = "INSERT INTO planner_entries (user_id, activity, plan_date, start_time, duration_hours, city, latitude, longitude, created_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, entry.getUserId());
            ps.setString(2, entry.getActivity());
            ps.setDate(3, Date.valueOf(entry.getPlanDate()));
            ps.setTime(4, Time.valueOf(entry.getStartTime()));
            ps.setInt(5, entry.getDurationHours());
            ps.setString(6, entry.getCity());
            ps.setBigDecimal(7, entry.getLatitude());
            ps.setBigDecimal(8, entry.getLongitude());
            return ps;
        }, keyHolder);

        Number key = keyHolder.getKey();
        if (key != null) {
            entry.setPlanId(key.longValue());
        }
        entry.setCreatedAt(LocalDateTime.now());
        return entry;
    }

    public boolean deleteByIdAndUserId(Long planId, Long userId) {
        String sql = "DELETE FROM planner_entries WHERE plan_id = ? AND user_id = ?";
        int rows = jdbcTemplate.update(sql, planId, userId);
        return rows > 0;
    }
}
