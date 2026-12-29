package com.keida.ctl;

import static org.junit.Assert.*;

import com.bestdps.data.Tables;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.junit.Test;

/** Every key used in the plugin exists, and no stored text is unused. */
public class TextTest
{

	private static void check(String call, Set<String> stored) throws Exception
	{
		var used = new TreeSet<String>();
		var pattern = Pattern.compile(call + "\\(\"([^\"]+)\"\\)");
		try (var files = Files.walk(Path.of("src/main/java")))
		{
			for (var file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator)
			{
				var m = pattern.matcher(Files.readString(file));
				while (m.find())
				{
					used.add(m.group(1));
				}
			}
		}
		assertFalse(used.isEmpty());
		assertEquals(new TreeSet<>(stored), used);
	}

	private static Set<String> keys(String table)
	{
		var out = new HashSet<String>();
		for (var row : Tables.rows(table))
		{
			assertEquals(row[0], 2, row.length);
			assertTrue("duplicate " + row[0], out.add(row[0]));
			assertFalse(row[1].isBlank());
		}
		return out;
	}

	@Test
	public void sidebarTextIsCompleteAndUsed() throws Exception
	{
		check("Text\\.of", keys("text.tsv"));
		for (String k : keys("text.tsv"))
		{
			assertFalse(Text.of(k).isEmpty());
		}
	}

	@Test
	public void itemGroupsAreCompleteAndUsed() throws Exception
	{
		check("Tables\\.(?:ids|names)", keys("item-groups.tsv"));
	}
}
