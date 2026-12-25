package com.civicfix.dto;

import java.util.Map;

/** Admin dashboard statistics — all values come from real SQL queries. */
public class DashboardStats {

    private long totalComplaints;
    private Map<String, Long> byStatus;
    private Map<String, Long> byCategory;
    private Map<String, Long> byDepartment;
    private long overdueCount;
    private long resolvedCount;
    private Double avgResolutionHours; // null when no resolved complaints exist

    public DashboardStats() {}

    public long getTotalComplaints() { return totalComplaints; }
    public void setTotalComplaints(long totalComplaints) { this.totalComplaints = totalComplaints; }

    public Map<String, Long> getByStatus() { return byStatus; }
    public void setByStatus(Map<String, Long> byStatus) { this.byStatus = byStatus; }

    public Map<String, Long> getByCategory() { return byCategory; }
    public void setByCategory(Map<String, Long> byCategory) { this.byCategory = byCategory; }

    public Map<String, Long> getByDepartment() { return byDepartment; }
    public void setByDepartment(Map<String, Long> byDepartment) { this.byDepartment = byDepartment; }

    public long getOverdueCount() { return overdueCount; }
    public void setOverdueCount(long overdueCount) { this.overdueCount = overdueCount; }

    public long getResolvedCount() { return resolvedCount; }
    public void setResolvedCount(long resolvedCount) { this.resolvedCount = resolvedCount; }

    public Double getAvgResolutionHours() { return avgResolutionHours; }
    public void setAvgResolutionHours(Double avgResolutionHours) { this.avgResolutionHours = avgResolutionHours; }
}
