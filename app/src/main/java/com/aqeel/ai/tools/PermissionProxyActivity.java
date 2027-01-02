package com.aqeel.ai.tools;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Translucent proxy activity used to request missing runtime permissions cleanly
 * from Chat or Live Voice tool calls without crashing non-Activity contexts.
 */
public final class PermissionProxyActivity extends Activity {
    private static final String EXTRA_REQUEST_ID = "request_id";
    private static final String EXTRA_PERMISSIONS = "permissions";
    private static final int REQUEST_CODE = 4201;

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final ConcurrentHashMap<Integer, CompletableFuture<Boolean>> PENDING = new ConcurrentHashMap<>();

    private int requestId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestId = getIntent() != null ? getIntent().getIntExtra(EXTRA_REQUEST_ID, -1) : -1;
        String[] perms = getIntent() != null ? getIntent().getStringArrayExtra(EXTRA_PERMISSIONS) : null;
        if (requestId == -1 || perms == null || perms.length == 0) {
            finish();
            return;
        }
        requestPermissions(perms, REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean allGranted = grantResults != null && grantResults.length > 0;
        if (allGranted) {
            for (int r : grantResults) {
                if (r != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
        }
        CompletableFuture<Boolean> future = PENDING.remove(requestId);
        if (future != null) future.complete(allGranted);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (requestId != -1) {
            CompletableFuture<Boolean> future = PENDING.remove(requestId);
            if (future != null && !future.isDone()) future.complete(false);
        }
    }

    public static String[] missingPermissions(Context context, String[] required) {
        List<String> missing = new ArrayList<>();
        for (String perm : required) {
            if (context.checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
                missing.add(perm);
            }
        }
        return missing.toArray(new String[0]);
    }

    /** Launches runtime permission dialog immediately without blocking the caller's tool timeout. */
    public static void requestNonBlocking(Context context, String[] missing) {
        if (missing == null || missing.length == 0) return;
        int id = NEXT_ID.getAndIncrement();
        PENDING.put(id, new CompletableFuture<>());
        Intent intent = new Intent(context.getApplicationContext(), PermissionProxyActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.putExtra(EXTRA_REQUEST_ID, id);
        intent.putExtra(EXTRA_PERMISSIONS, missing);
        context.getApplicationContext().startActivity(intent);
    }
}
