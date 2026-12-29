package com.keida.ctl;

import static org.junit.Assert.*;

import java.util.*;
import net.runelite.client.config.RuneScapeProfile;
import net.runelite.client.config.RuneScapeProfileType;
import org.junit.Test;

public class SavedStateTest
{
	@Test
	public void bankRoundTripAndForget()
	{
		long time = System.currentTimeMillis() - 60000;
		var saved = new SavedState.Bank(time, Set.of(30750, 30753, 30756));
		var decoded = SavedState.readBank(saved.encode());
		assertNotNull(decoded);
		assertEquals(saved.ids, decoded.ids);
		assertEquals(time, decoded.timestamp);
		var snapshot = EquipmentSnapshot.empty().restore(decoded).containers(Set.of(4587), Set.of(4151));
		assertTrue(snapshot.rememberedBank);
		assertEquals(time, snapshot.bankTimestamp);
		assertTrue(snapshot.bankLabel().contains("may be stale"));
		assertTrue(snapshot.owned().containsAll(saved.ids));
		var refreshed = snapshot.bank(Set.of(30753));
		assertFalse(refreshed.rememberedBank);
		assertFalse(refreshed.owned().contains(30750));
		var forgotten = snapshot.forgetBank();
		assertFalse(forgotten.bankScanned);
		assertEquals(Set.of(4587, 4151), forgotten.owned());
		assertTrue(SavedState.readBank(new SavedState.Bank(time, Set.of()).encode()).ids.isEmpty());
	}

	@Test
	public void corruptSnapshotsAndSettingsFallBack()
	{
		for (String bad : List.of("", "2|1|4587", "1|0|4587", "1|1|0", "1|1|x", "1|1|1,", "1|" + Long.MAX_VALUE + "|1"))
		{
			assertNull(SavedState.readBank(bad));
		}
		assertEquals(SavedState.Preferences.defaults().encode(), SavedState.Preferences.decode("broken").encode());
	}

	@Test
	public void validatesCharacterAndGameMode()
	{
		var profiles = List.of(
			new RuneScapeProfile("test-a", RuneScapeProfileType.STANDARD, 111L, "key-a"),
			new RuneScapeProfile("test-b", RuneScapeProfileType.STANDARD, 222L, "key-b")
		);
		assertTrue(SavedState.matchesProfile(profiles, "key-a", 111L, RuneScapeProfileType.STANDARD));
		assertFalse(SavedState.matchesProfile(profiles, "key-a", 222L, RuneScapeProfileType.STANDARD));
		assertFalse(SavedState.matchesProfile(profiles, "key-a", 111L, RuneScapeProfileType.BETA));
		assertFalse(SavedState.matchesProfile(profiles, null, 111L, RuneScapeProfileType.STANDARD));
	}

	/** Parts that lower the price of gear are kept from the bank, and other things aren't. */
	@Test
	public void bankKeepsGearAndItsParts()
	{
		// A Magic fang, Saradomin's light, an orb, an uncharged Scythe, tome, blowpipe and crystal bow, and a whip.
		for (int id : new int[] { 12932, 13256, 24511, 22486, 20716, 12924, 25862, 4151 })
		{
			assertTrue("" + id, CombatTrainingLabPlugin.isGear(id));
		}
		// Coins, a shark and a prayer potion.
		for (int id : new int[] { 995, 385, 2434 })
		{
			assertFalse("" + id, CombatTrainingLabPlugin.isGear(id));
		}
	}
}
