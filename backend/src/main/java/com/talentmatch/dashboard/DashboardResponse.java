package com.talentmatch.dashboard;

import java.time.Instant;
import java.util.List;

import com.talentmatch.user.Role;

/** Role-specific dashboard: KPI cards and chart-ready series, all computed from the database. */
public record DashboardResponse(Role role, List<Indicator> indicators, List<Chart> charts, Instant generatedAt) {

    public record Indicator(String key, String label, long value) {
    }

    /** type is a Chart.js chart type hint (bar, doughnut, line). */
    public record Chart(String key, String label, String type, List<Point> points) {
    }

    public record Point(String label, long value) {
    }
}
