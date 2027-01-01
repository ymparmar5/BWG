package com.example.focus;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.focus.data.FocusPreferences;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Basic instrumented smoke test verifying package identity and default opt-in safety flags.
 */
@RunWith(AndroidJUnit4.class)
public class AppSmokeTest {

    @Test
    public void appContextAndDefaultOptInPreferences() {
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Assert.assertEquals("com.example.focus", appContext.getPackageName());

        FocusPreferences prefs = new FocusPreferences(appContext);
        Assert.assertTrue("18+ protection must remain enabled", prefs.isAdultBlockerEnabled());
    }
}
