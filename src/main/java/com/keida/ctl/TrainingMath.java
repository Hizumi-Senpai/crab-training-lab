package com.keida.ctl;

/** Pure training calculations. DPS means damage which actually awards melee XP. */
public final class TrainingMath {
    public enum Skill {
        ATTACK, STRENGTH, DEFENCE, RANGED, MAGIC;
        @Override public String toString(){return name().charAt(0)+name().substring(1).toLowerCase(java.util.Locale.ROOT);}
    }
    public enum Stance {
        ACCURATE, AGGRESSIVE, DEFENSIVE, CONTROLLED;
        public double share(Skill skill) {
            if(skill==Skill.RANGED||skill==Skill.MAGIC)return 0;
            if (this == CONTROLLED) return 1.0 / 3;
            return (this == ACCURATE && skill == Skill.ATTACK
                || this == AGGRESSIVE && skill == Skill.STRENGTH
                || this == DEFENSIVE && skill == Skill.DEFENCE) ? 1 : 0;
        }
    }
    private TrainingMath() { }
    public static int xpForLevel(int level) {
        if (level < 1 || level > 99) throw new IllegalArgumentException("level must be 1-99");
        int points = 0;
        for (int i = 1; i < level; i++) points += (int)Math.floor(i + 300 * Math.pow(2, i / 7.0));
        return points / 4;
    }
    public static long remaining(int currentXp, int level) {
        if (currentXp < 0 || currentXp > 200_000_000) throw new IllegalArgumentException("invalid XP");
        return Math.max(0L, (long)xpForLevel(level) - currentXp);
    }
    public static double xpPerHour(Skill skill, Stance stance, double dps, double multiplier, double uptime) {
        if (skill == null || stance == null || !Double.isFinite(dps) || dps < 0
            || !Double.isFinite(multiplier) || multiplier < 0 || !Double.isFinite(uptime) || uptime < 0 || uptime > 1)
            throw new IllegalArgumentException("invalid training inputs");
        return dps * 3600 * 4 * multiplier * uptime * stance.share(skill);
    }
    public static double hours(long remaining, double rate) {
        if (remaining < 0 || !Double.isFinite(rate) || rate < 0) throw new IllegalArgumentException("invalid rate");
        return remaining == 0 ? 0 : rate == 0 ? Double.POSITIVE_INFINITY : remaining / rate;
    }
    public static double hoursSaved(long remaining, double baseline, double alternative) {
        if (baseline <= 0 || alternative <= 0) return Double.NaN;
        return hours(remaining, baseline) - hours(remaining, alternative);
    }
    public static double gpPerHourSaved(long netGp, double hoursSaved) {
        return netGp >= 0 && hoursSaved > 0 && Double.isFinite(hoursSaved) ? netGp / hoursSaved : Double.NaN;
    }
}
