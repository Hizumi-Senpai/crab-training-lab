package com.bestdps.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads the bundled tab-separated reference tables, skipping blank and comment lines. */
public final class Tables
{
	private Tables() { }

	public static List<String[]> rows(String resource)
	{
		List<String[]> rows = new ArrayList<>();
		try (var in = Tables.class.getResourceAsStream("/com/keida/ctl/" + resource))
		{
			if (in == null) throw new IOException("Missing table " + resource);
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			for (String line; (line = reader.readLine()) != null; )
			{
				if (!line.startsWith("#") && !line.isBlank()) rows.add(line.split("\t", -1));
			}
		}
		catch (IOException e)
		{
			throw new IllegalStateException(e);
		}
		return rows;
	}
}
