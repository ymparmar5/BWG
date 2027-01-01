package com.example.focus;

import com.example.focus.util.PermissionGateHelper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PermissionGateHelperTest {

    @Test
    public void blocksProceedUntilBothRequiredPermissionsGranted() {
        assertFalse(PermissionGateHelper.canProceed(false, false));
        assertFalse(PermissionGateHelper.canProceed(true, false));
        assertFalse(PermissionGateHelper.canProceed(false, true));
        assertTrue(PermissionGateHelper.canProceed(true, true));
    }

    @Test
    public void formatsCountsAndButtonLabelAccurately() {
        assertEquals(0, PermissionGateHelper.countGrantedRequired(false, false));
        assertEquals(1, PermissionGateHelper.countGrantedRequired(true, false));
        assertEquals(1, PermissionGateHelper.countGrantedRequired(false, true));
        assertEquals(2, PermissionGateHelper.countGrantedRequired(true, true));

        assertEquals("Grant 2 required permissions", PermissionGateHelper.getContinueButtonLabel(false, false));
        assertEquals("Grant 1 required permission", PermissionGateHelper.getContinueButtonLabel(true, false));
        assertEquals("Grant 1 required permission", PermissionGateHelper.getContinueButtonLabel(false, true));
        assertEquals("Continue to Focus", PermissionGateHelper.getContinueButtonLabel(true, true));
    }
}
