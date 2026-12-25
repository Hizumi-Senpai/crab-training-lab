package com.keida.ctl;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.keida.ctl.TrainingMath.*;

public class TrainingMathTest {
    @Test public void knownLevelThresholds() {
        assertEquals(0, xpForLevel(1)); assertEquals(83, xpForLevel(2));
        assertEquals(1986068, xpForLevel(80)); assertEquals(13034431, xpForLevel(99));
    }
    @Test public void crabDedicatedStrength() {
        assertEquals(113400, xpPerHour(Skill.STRENGTH, Stance.AGGRESSIVE, 9, .875, 1), .0001);
    }
    @Test public void incorrectStanceAwardsNoSelectedXp() {
        assertEquals(0, xpPerHour(Skill.STRENGTH, Stance.ACCURATE, 10, .875, 1), .0001);
        assertEquals(0, xpPerHour(Skill.ATTACK, Stance.DEFENSIVE, 10, .875, 1), .0001);
    }
    @Test public void sharedXpPerSkill() {
        for (Skill s : new Skill[]{Skill.ATTACK,Skill.STRENGTH,Skill.DEFENCE}) assertEquals(39900, xpPerHour(s, Stance.CONTROLLED, 9.5, .875, 1), .0001);
    }
    @Test public void uptimeScalesRate() {
        assertEquals(113400*.9, xpPerHour(Skill.STRENGTH, Stance.AGGRESSIVE, 9, .875, .9), .0001);
    }
    @Test public void timeAndEconomics() {
        double saved = hoursSaved(5_000_000, 100_000, 110_000);
        assertEquals(50.0-5000000.0/110000, saved, .00001);
        assertEquals(10_000_000/saved, gpPerHourSaved(10_000_000, saved), .00001);
        assertTrue(Double.isNaN(gpPerHourSaved(10,0)));
        assertTrue(Double.isNaN(hoursSaved(100,0,10)));
    }
    @Test public void completeGoalAndZeroRate() {
        assertEquals(0, remaining(13_034_432,99)); assertEquals(0, hours(0,0),0);
        assertEquals(Double.POSITIVE_INFINITY, hours(100,0),0);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectInvalidUptime() {
        xpPerHour(Skill.STRENGTH,Stance.AGGRESSIVE,9,.875,1.01);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectInvalidTarget() { xpForLevel(100); }
    @Test(expected=IllegalArgumentException.class) public void rejectNonfiniteDps() {
        xpPerHour(Skill.STRENGTH,Stance.AGGRESSIVE,Double.NaN,.875,1);
    }
}
