package com.keida.ctl;

import com.bestdps.data.Tables;
import java.util.*;

/** Longer sidebar explanations and unlock conditions, kept in text.tsv and unlocks.tsv. */
final class Text
{

	private static final Map<String, String> ENTRIES = new HashMap<>();
	private static final Map<String, String> UNLOCKS = new HashMap<>();

	static
	{
		for (var row : Tables.rows("unlocks.tsv"))
		{
			UNLOCKS.put(row[0], row[1]);
		}
		for (var row : Tables.rows("text.tsv"))
		{
			ENTRIES.put(row[0], row[1].replace("\\n", "\n"));
		}
	}

	private Text() {}

	/** What an unlock condition asks for; null for ordinary levels. */
	static String unlock(String key)
	{
		return UNLOCKS.get(key);
	}

	static String of(String key)
	{
		var text = ENTRIES.get(key);
		if (text == null)
		{
			throw new IllegalArgumentException("Missing text " + key);
		}
		return text;
	}
}
