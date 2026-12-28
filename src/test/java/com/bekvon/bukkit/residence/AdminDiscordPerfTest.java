package com.bekvon.bukkit.residence;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.Test;

import com.bekvon.bukkit.residence.auction.DiscordSrvHook;
import com.bekvon.bukkit.residence.discord.ResidenceDiscordManager;
import com.bekvon.bukkit.residence.discord.ResidenceDiscordManager.EventType;
import com.bekvon.bukkit.residence.protection.ClaimedResidence;
import com.bekvon.bukkit.residence.protection.FlagPermissions;
import com.bekvon.bukkit.residence.protection.FlagSnapshotManager;
import com.bekvon.bukkit.residence.protection.FlagSnapshotManager.FlagDiffEntry;
import com.bekvon.bukkit.residence.protection.ResidenceLockdownManager;
import com.bekvon.bukkit.residence.protection.ResidencePermissions;
import com.bekvon.bukkit.residence.selection.SelectionManager;
import com.bekvon.bukkit.residence.utils.ResidenceLagScanner;
import com.bekvon.bukkit.residence.utils.ResidenceLagScanner.Severity;

class AdminDiscordPerfTest {

    @Test
    void smartSelectDefaultsToFalse() {
        assertFalse(SelectionManager.isSmartSelect());
    }

    @Test
    void lagScannerHeatScoreAndSeverityWork() {
        int low = ResidenceLagScanner.computeHeatScore(2, 5, 1, 0, 0, 1, 2, 0, 0, 0, 0);
        int high = ResidenceLagScanner.computeHeatScore(20, 40, 2, 5, 2, 10, 5, 0, 10, 4, 2);
        assertEquals(2 * 4 + 5 + 2 + 6 + 4, low);
        assertEquals(Severity.NORMAL, ResidenceLagScanner.classifySeverity(low, 50, 120));
        assertEquals(Severity.WARN, ResidenceLagScanner.classifySeverity(65, 50, 120));
        assertEquals(Severity.CRITICAL, ResidenceLagScanner.classifySeverity(high, 50, 120));
    }

    @Test
    void discordManagerTogglesAndOfflineRecordWork() {
        ResidenceDiscordManager dm = new ResidenceDiscordManager(null);
        assertTrue(dm.isEventEnabled(EventType.CREATE));
        assertFalse(dm.toggleEvent(EventType.CREATE));
        assertTrue(dm.toggleEvent(EventType.CREATE));

        dm.setEnabled(false);
        assertFalse(dm.isEnabled());
        dm.setEnabled(true);
        assertTrue(dm.isEnabled());

        String msg = dm.sendTestMessage(null, "residence-test");
        assertTrue(msg.contains("未安裝 DiscordSRV"));
        assertEquals(1, dm.getFailedCount());
        assertEquals(1, dm.getRecentDispatches().size());
    }

    public static final class FakeJda {
        public Object getTextChannelById(String id) {
            return "123456789012345678".equals(id) ? "jda-channel:" + id : null;
        }
    }

    public static final class FakeDiscordSrv {
        private final FakeJda jda = new FakeJda();
        private boolean mainTextChannelCalled = false;

        public Object getDestinationTextChannelForGameChannelName(String name) {
            if ("residence-custom".equals(name) || "auction-custom".equals(name)) {
                return "mapped-channel:" + name;
            }
            return null;
        }

        public FakeJda getJda() {
            return jda;
        }

        public Object getMainTextChannel() {
            mainTextChannelCalled = true;
            return "main-chat-channel";
        }
    }

    @Test
    void discordResolveChannelNeverFallsBackToMainTextChannel() {
        FakeDiscordSrv srv = new FakeDiscordSrv();

        // 已設定的遊戲頻道名稱與純數字頻道 ID 應可正確解析
        assertEquals("mapped-channel:residence-custom",
                ResidenceDiscordManager.resolveChannel(srv, FakeDiscordSrv.class, "residence-custom"));
        assertEquals("jda-channel:123456789012345678",
                ResidenceDiscordManager.resolveChannel(srv, FakeDiscordSrv.class, "123456789012345678"));
        assertEquals("mapped-channel:auction-custom",
                DiscordSrvHook.resolveChannel(srv, FakeDiscordSrv.class, "auction-custom"));
        assertEquals("jda-channel:123456789012345678",
                DiscordSrvHook.resolveChannel(srv, FakeDiscordSrv.class, "123456789012345678"));

        // 未設定的預設頻道名稱與空值不可退回主聊天頻道
        assertNull(ResidenceDiscordManager.resolveChannel(srv, FakeDiscordSrv.class, "residence"));
        assertNull(ResidenceDiscordManager.resolveChannel(srv, FakeDiscordSrv.class, "residence-admin"));
        assertNull(ResidenceDiscordManager.resolveChannel(srv, FakeDiscordSrv.class, "  "));
        assertNull(DiscordSrvHook.resolveChannel(srv, FakeDiscordSrv.class, "auction"));
        assertNull(DiscordSrvHook.resolveChannel(srv, FakeDiscordSrv.class, ""));
        assertFalse(srv.mainTextChannelCalled, "未設定頻道時不可呼叫 getMainTextChannel() 外洩至主聊天頻道");
    }

    @Test
    void lockdownLockAndUnlockRestoreExactFlags() throws Exception {
        ClaimedResidence res = allocateWithPerms("LockTest");
        res.getPermissions().cuboidFlags.put("build", false);
        res.getPermissions().cuboidFlags.put("tp", true);

        ResidenceLockdownManager mgr = new ResidenceLockdownManager(null);
        assertTrue(mgr.lock(res, null, "測試鎖定", false));
        assertTrue(mgr.isLocked("LockTest"));
        assertEquals(Boolean.FALSE, res.getPermissions().cuboidFlags.get("tp"));
        assertEquals(Boolean.FALSE, res.getPermissions().cuboidFlags.get("hopper-in"));

        assertTrue(mgr.unlock(res, null));
        assertFalse(mgr.isLocked("LockTest"));
        assertEquals(Boolean.TRUE, res.getPermissions().cuboidFlags.get("tp"));
        assertEquals(Boolean.FALSE, res.getPermissions().cuboidFlags.get("build"));
        assertNull(res.getPermissions().cuboidFlags.get("hopper-in"));
    }

    @Test
    void flagSnapshotUndoAndDiffWork() throws Exception {
        ClaimedResidence a = allocateWithPerms("ResA");
        a.getPermissions().cuboidFlags.put("build", false);
        a.getPermissions().cuboidFlags.put("pvp", false);

        ClaimedResidence b = allocateWithPerms("ResB");
        b.getPermissions().cuboidFlags.put("build", false);
        b.getPermissions().cuboidFlags.put("pvp", true);
        b.getPermissions().cuboidFlags.put("shop", true);

        List<FlagDiffEntry> diffs = FlagSnapshotManager.computeDiff(a, b);
        assertEquals(2, diffs.size());

        FlagSnapshotManager snap = new FlagSnapshotManager();
        snap.recordSnapshot(a);
        a.getPermissions().cuboidFlags.put("pvp", true);
        a.getPermissions().cuboidFlags.put("tnt", true);

        assertTrue(snap.undoLastChange(a, null, true));
        assertEquals(Boolean.FALSE, a.getPermissions().cuboidFlags.get("pvp"));
        assertNull(a.getPermissions().cuboidFlags.get("tnt"));
    }

    private static ClaimedResidence allocateWithPerms(String name) throws Exception {
        ClaimedResidence res = allocateDummy(ClaimedResidence.class);
        ResidencePermissions perms = allocateDummy(ResidencePermissions.class);

        Field cuboidField = FlagPermissions.class.getDeclaredField("cuboidFlags");
        cuboidField.setAccessible(true);
        cuboidField.set(perms, new ConcurrentHashMap<String, Boolean>());

        Field nameField = ClaimedResidence.class.getDeclaredField("resName");
        nameField.setAccessible(true);
        nameField.set(res, name);

        Field resField = ResidencePermissions.class.getDeclaredField("residence");
        resField.setAccessible(true);
        resField.set(perms, res);

        Field resPermsField = ClaimedResidence.class.getDeclaredField("perms");
        resPermsField.setAccessible(true);
        resPermsField.set(res, perms);
        return res;
    }

    private static <T> T allocateDummy(Class<T> clazz) {
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field f = unsafeClass.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            Object unsafe = f.get(null);
            return clazz.cast(unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, clazz));
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
