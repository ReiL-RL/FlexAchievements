/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  ru.flexachievements.storage.Storage
 */
package ru.flexachievements.storage;

import java.util.UUID;

public interface Storage {
    public void init();

    public int getProgress(UUID var1, String var2);

    public int addProgress(UUID var1, String var2, int var3);

    public boolean isUnlocked(UUID var1, String var2);

    public void unlock(UUID var1, String var2);

    public int getLevel(UUID var1);

    public int getLevelXp(UUID var1);

    public void setLevelData(UUID var1, int var2, int var3);

    public boolean isLevelRewardClaimed(UUID var1, int var2);

    public void claimLevelReward(UUID var1, int var2);

    public String getLanguage(UUID var1);

    public void setLanguage(UUID var1, String var2);

    public void close();
}

