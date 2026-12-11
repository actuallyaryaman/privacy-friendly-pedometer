/*
    Privacy Friendly Pedometer is licensed under the GPLv3.
    Copyright (C) 2017  Tobias Neidig

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program. If not, see <http://www.gnu.org/licenses/>.
*/
package org.a4real.pedometer.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.a4real.pedometer.R;
import org.a4real.pedometer.backup.PendingBackupImport;
import org.a4real.pedometer.backup.RestoreJournal;
import org.a4real.pedometer.backup.RestoreStartupRecovery;
import org.a4real.pedometer.tutorial.TutorialActivity;
import org.a4real.pedometer.ui.RestoreRecoveryHost;

import java.io.IOException;

/**
 * @author Karola Marky
 * @version 20161105
 */

public class SplashActivity extends AppCompatActivity {

    private RestoreStartupRecovery.Listener listener;
    private TextView titleView;
    private TextView messageView;
    private ProgressBar progressView;
    private Button retryView;
    private Button restoreView;
    private Button discardView;
    private RestoreRecoveryHost mRestoreRecoveryHost;
    private RestoreRecoveryHost.Model renderedRecovery;
    private boolean listenerAttached;
    private boolean normalStarted;
    private boolean destroyed;

    private final RestoreRecoveryHost.Actions mRestoreRecoveryActions = new RestoreRecoveryHost.Actions() {
        @Override
        public void onRetry() {
            retryRecovery();
        }

        @Override
        public void onRestore() {
            restorePending();
        }

        @Override
        public void onDiscard() {
            discardPending();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.AppTheme_NoActionBar);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash_recovery);
        bindViews();
        setupRestoreRecoveryHost();
        listener = new RestoreStartupRecovery.Listener() {
            @Override
            public void onRecoveryStarted() {
                if (!destroyed) {
                    showRecoveryRunning();
                }
            }

            @Override
            public void onRecoveryFinished(boolean success) {
                if (destroyed) {
                    return;
                }
                if (success) {
                    reevaluate(null);
                } else {
                    showRecoveryFailed();
                }
            }

            @Override
            public void onPendingApplyStarted() {
                if (!destroyed) {
                    showPendingRunning(R.string.restore_pending_running);
                }
            }

            @Override
            public void onPendingApplyFinished(boolean success) {
                if (destroyed) {
                    return;
                }
                reevaluate(success ? null : getString(R.string.restore_pending_failed));
            }

            @Override
            public void onPendingDiscardStarted() {
                if (!destroyed) {
                    showPendingRunning(R.string.restore_pending_discarding);
                }
            }

            @Override
            public void onPendingDiscardFinished(boolean success) {
                if (destroyed) {
                    return;
                }
                reevaluate(success ? null : getString(R.string.restore_pending_discard_failed));
            }
        };

        RestoreJournal.State state = readStateOrNull();
        if (state == null) {
            showRecovery(getString(R.string.restore_recovery_unreadable));
            attach();
        } else if (state != RestoreJournal.State.ABSENT) {
            showRecovery(getString(R.string.restore_recovery_message));
            attach();
        } else if (hasPending()) {
            showRestoreReady(null);
            attach();
        } else {
            openNormal();
        }
    }

    private void bindViews() {
        titleView = findViewById(R.id.restore_recovery_title);
        messageView = findViewById(R.id.restore_recovery_message);
        progressView = findViewById(R.id.restore_recovery_progress);
        retryView = findViewById(R.id.restore_recovery_retry);
        restoreView = findViewById(R.id.restore_pending_restore);
        discardView = findViewById(R.id.restore_pending_discard);

        retryView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                retryRecovery();
            }
        });
        restoreView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                restorePending();
            }
        });
        discardView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                discardPending();
            }
        });
    }

    private void setupRestoreRecoveryHost() {
        ViewGroup container = findViewById(R.id.restore_recovery_container);
        if (container == null) {
            return;
        }
        View recoveryView = getLayoutInflater().inflate(R.layout.restore_recovery, container, false);
        container.addView(recoveryView);
        if (!(recoveryView instanceof RestoreRecoveryHost)) {
            return;
        }
        mRestoreRecoveryHost = (RestoreRecoveryHost) recoveryView;
        View root = findViewById(R.id.restore_recovery_root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child != container) {
                    child.setVisibility(View.GONE);
                }
            }
        }
    }

    private void retryRecovery() {
        if (destroyed || normalStarted || renderedRecovery == null || !renderedRecovery.retryEnabled) {
            return;
        }
        showPendingRunning(R.string.restore_recovery_running, true);
        RestoreStartupRecovery.retry(SplashActivity.this);
    }

    private void restorePending() {
        if (destroyed || normalStarted || renderedRecovery == null || !renderedRecovery.restoreEnabled) {
            return;
        }
        showPendingRunning(R.string.restore_pending_running);
        RestoreStartupRecovery.requestPendingApply(SplashActivity.this);
    }

    private void discardPending() {
        if (destroyed || normalStarted || renderedRecovery == null || !renderedRecovery.discardEnabled) {
            return;
        }
        showPendingRunning(R.string.restore_pending_discarding);
        RestoreStartupRecovery.requestPendingDiscard(SplashActivity.this);
    }

    private void attach() {
        if (!listenerAttached) {
            listenerAttached = true;
            RestoreStartupRecovery.attach(this, listener);
        }
    }

    private RestoreJournal.State readStateOrNull() {
        try {
            return RestoreStartupRecovery.readState(this);
        } catch (IOException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private boolean hasPending() {
        try {
            return new PendingBackupImport(this).hasPending();
        } catch (IOException e) {
            return true;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private void reevaluate(String failureMessage) {
        if (destroyed || normalStarted) {
            return;
        }
        RestoreJournal.State state = readStateOrNull();
        if (state == null) {
            showRecoveryFailed();
            return;
        }
        if (state != RestoreJournal.State.ABSENT) {
            if (failureMessage != null) {
                showRecoveryFailed();
            } else {
                showRecovery(getString(R.string.restore_recovery_message));
            }
            return;
        }
        if (hasPending()) {
            showRestoreReady(failureMessage);
            return;
        }
        openNormal();
    }

    private void render(RestoreRecoveryHost.Model model) {
        if (destroyed || normalStarted) {
            return;
        }
        renderedRecovery = model;
        if (mRestoreRecoveryHost != null) {
            mRestoreRecoveryHost.bindRestoreRecovery(model, mRestoreRecoveryActions);
            return;
        }
        titleView.setText(model.title);
        messageView.setText(model.message);
        progressView.setVisibility(model.progressVisible ? View.VISIBLE : View.GONE);
        retryView.setVisibility(model.retryVisible ? View.VISIBLE : View.GONE);
        retryView.setEnabled(model.retryEnabled);
        restoreView.setVisibility(model.restoreVisible ? View.VISIBLE : View.GONE);
        restoreView.setEnabled(model.restoreEnabled);
        discardView.setVisibility(model.discardVisible ? View.VISIBLE : View.GONE);
        discardView.setEnabled(model.discardEnabled);
    }

    private RestoreRecoveryHost.Model recoveryModel(String message,
                                                    boolean progressVisible,
                                                    boolean retryEnabled) {
        return new RestoreRecoveryHost.Model(
                getString(R.string.restore_recovery_title),
                message,
                progressVisible,
                true, retryEnabled,
                false, false,
                false, false);
    }

    private void showRecovery(String message) {
        render(recoveryModel(message, true, false));
    }

    private void showRecoveryRunning() {
        render(recoveryModel(getString(R.string.restore_recovery_running), true, false));
    }

    private void showRecoveryFailed() {
        render(recoveryModel(getString(R.string.restore_recovery_failed_generic), false, true));
    }

    private void showRestoreReady(String failureMessage) {
        render(new RestoreRecoveryHost.Model(
                getString(R.string.restore_pending_title),
                failureMessage != null
                        ? failureMessage
                        : getString(R.string.restore_pending_message),
                false,
                false, false,
                true, true,
                true, true));
    }

    private void showPendingRunning(int messageRes) {
        showPendingRunning(messageRes, false);
    }

    private void showPendingRunning(int messageRes, boolean recoveryRetry) {
        render(new RestoreRecoveryHost.Model(
                getString(recoveryRetry
                        ? R.string.restore_recovery_title
                        : R.string.restore_pending_title),
                getString(messageRes),
                true,
                recoveryRetry, false,
                !recoveryRetry, false,
                !recoveryRetry, false));
    }

    private void openNormal() {
        if (normalStarted || destroyed) {
            return;
        }
        normalStarted = true;
        Intent mainIntent = new Intent(SplashActivity.this, TutorialActivity.class);
        SplashActivity.this.startActivity(mainIntent);
        SplashActivity.this.finish();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (listenerAttached) {
            RestoreStartupRecovery.detach(listener);
            listenerAttached = false;
        }
        super.onDestroy();
    }
}
