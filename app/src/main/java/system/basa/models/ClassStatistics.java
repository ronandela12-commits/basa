// app/src/main/java/system/basa/models/ClassStatistics.java
package system.basa.models;

import java.io.Serializable;

public class ClassStatistics implements Serializable {
    public int totalStudents;
    public int activeStudents;
    public float classAvg;
    public int easyCount;
    public int mediumCount;
    public int hardCount;
    public float completionRate;
    public int lowPerformers; // < 60%
    public int highPerformers; // > 80%
    public int strugglingCount;
    public float classGrowthTrend; // percentage change

    public ClassStatistics() {
        this.totalStudents = 0;
        this.activeStudents = 0;
        this.classAvg = 0;
        this.easyCount = 0;
        this.mediumCount = 0;
        this.hardCount = 0;
        this.completionRate = 0;
        this.lowPerformers = 0;
        this.highPerformers = 0;
    }

    public int getTotalLevelCount() {
        return easyCount + mediumCount + hardCount;
    }

    public float getEasyPercentage() {
        int total = getTotalLevelCount();
        return total > 0 ? (easyCount * 100f) / total : 0;
    }

    public float getMediumPercentage() {
        int total = getTotalLevelCount();
        return total > 0 ? (mediumCount * 100f) / total : 0;
    }

    public float getHardPercentage() {
        int total = getTotalLevelCount();
        return total > 0 ? (hardCount * 100f) / total : 0;
    }

    public String getTrendIndicator() {
        if (classGrowthTrend > 0) return "📈";
        if (classGrowthTrend < 0) return "📉";
        return "➡️";
    }

    public String getTrendColor() {
        if (classGrowthTrend > 0) return "#10B981";
        if (classGrowthTrend < 0) return "#DC2626";
        return "#6B7280";
    }
}