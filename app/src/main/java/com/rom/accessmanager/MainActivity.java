package com.rom.accessmanager;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Accessibility services screen in the style of the classic Settings app. */
public class MainActivity extends PreferenceActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.accessibility_title);
        setPreferenceScreen(getPreferenceManager().createPreferenceScreen(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        PreferenceScreen screen = getPreferenceScreen();
        screen.removeAll();

        AccessibilityManager am =
                (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> installed = am.getInstalledAccessibilityServiceList();
        Set<String> enabled = getEnabledServices();
        PackageManager pm = getPackageManager();

        PreferenceCategory category = new PreferenceCategory(this);
        category.setTitle(R.string.services_category);
        screen.addPreference(category);

        if (installed.isEmpty()) {
            Preference none = new Preference(this);
            none.setTitle(R.string.empty);
            none.setSelectable(false);
            category.addPreference(none);
            return;
        }

        for (final AccessibilityServiceInfo info : installed) {
            final ResolveInfo ri = info.getResolveInfo();
            final String flat = new ComponentName(ri.serviceInfo.packageName,
                    ri.serviceInfo.name).flattenToString();
            final CharSequence label = ri.loadLabel(pm);

            final SwitchPreference pref = new SwitchPreference(this);
            pref.setTitle(label);
            pref.setIcon(ri.loadIcon(pm));
            pref.setPersistent(false);
            pref.setChecked(enabled.contains(flat));
            pref.setOnPreferenceChangeListener(new Preference.OnPreferenceChangeListener() {
                @Override
                public boolean onPreferenceChange(Preference preference, Object newValue) {
                    boolean on = (Boolean) newValue;
                    if (on) {
                        confirmEnable(info, label, flat);
                        return false; // state is refreshed after confirmation
                    }
                    setService(flat, false);
                    return true;
                }
            });
            category.addPreference(pref);
        }
    }

    private void confirmEnable(AccessibilityServiceInfo info, CharSequence label,
                               final String flat) {
        CharSequence description = info.loadDescription(getPackageManager());
        String message = getString(R.string.enable_message, label);
        if (!TextUtils.isEmpty(description)) {
            message = message + "\n\n" + description;
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.enable_title, label))
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        setService(flat, true);
                        refresh();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private Set<String> getEnabledServices() {
        Set<String> result = new LinkedHashSet<String>();
        String value = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (!TextUtils.isEmpty(value)) {
            for (String s : value.split(":")) {
                ComponentName cn = ComponentName.unflattenFromString(s);
                if (cn != null) {
                    result.add(cn.flattenToString());
                }
            }
        }
        return result;
    }

    private void setService(String flat, boolean on) {
        Set<String> enabled = getEnabledServices();
        if (on) {
            enabled.add(flat);
        } else {
            enabled.remove(flat);
        }
        try {
            ContentResolver cr = getContentResolver();
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    TextUtils.join(":", enabled));
            Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED,
                    enabled.isEmpty() ? 0 : 1);
        } catch (SecurityException e) {
            Toast.makeText(this, R.string.no_permission, Toast.LENGTH_LONG).show();
        }
    }
}
