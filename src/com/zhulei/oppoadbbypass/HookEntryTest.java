package com.zhulei.oppoadbbypass;

public final class HookEntryTest {
    public static void main(String[] args) {
        assertTrue(HookEntry.shouldHook("com.android.packageinstaller"),
                "package installer should be hooked");
        assertTrue(HookEntry.shouldHook("com.oplus.appdetail"),
                "appdetail should be hooked for auto continue");
        assertFalse(HookEntry.shouldHook("android"),
                "android system_server should not be hooked");
        assertEquals(9, HookEntry.skipAppDetailReason(),
                "skip appdetail should use the package installer's built-in skip reason");
        assertEquals(0, HookEntry.safeScanOrdinal(),
                "safe scan result should use the package installer's SAFE enum ordinal");
        assertEquals(0, HookEntry.disabledSwitchValue(),
                "OPPO ad switches should be forced off");
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean value, String message) {
        if (value) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }
}
