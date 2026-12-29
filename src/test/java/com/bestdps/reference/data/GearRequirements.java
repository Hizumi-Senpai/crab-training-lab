/* Derived from Best DPS by Noid (2026), BSD-2-Clause. Full notice: META-INF/licenses/best-dps.txt. Pinned source 1ee5b22ba1475ce31cd671e4c08bf83ab16a9c56. */
package com.bestdps.reference.data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class GearRequirements
{
	public static final GearRequirements NONE = new GearRequirements(Collections.emptyMap(), Collections.emptySet());

	private final Map<String, Integer> skills;
	private final Set<String> quests;

	public GearRequirements(Map<String, Integer> skills, Set<String> quests)
	{
		this.skills = Collections.unmodifiableMap(new LinkedHashMap<>(skills == null ? Collections.emptyMap() : skills));
		this.quests = Collections.unmodifiableSet(new LinkedHashSet<>(quests == null ? Collections.emptySet() : quests));
	}

	public Map<String, Integer> getSkills()
	{
		return skills;
	}

	public Set<String> getQuests()
	{
		return quests;
	}

	public boolean isEmpty()
	{
		return skills.isEmpty() && quests.isEmpty();
	}
}
