package com.keida.ctl;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class CombatTrainingLabPluginTest {
    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(CombatTrainingLabPlugin.class);
        RuneLite.main(args);
    }
}
