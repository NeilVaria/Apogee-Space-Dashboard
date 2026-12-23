package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.MissionPolicy;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/** Pure decisions shared by startup, snapshot replacement and alarm broadcasts. */
final class AlarmWork {
    enum Action { CANCEL, ARM, RECOVER, DELIVER }

    static Action decide(Launch launch,long age,long now,long armed,long sent,
                         boolean enabled,boolean fired) {
        if (!enabled || launch==null || launch.getNetUtc()==null) return Action.CANCEL;
        long net = launch.getNetUtc();
        if (sent==net || !MissionPolicy.canAlert(launch,age,now,armed==net)) return Action.CANCEL;
        if (net-MissionPolicy.LEAD>now) return Action.ARM;
        if (armed!=net) return Action.CANCEL;
        return fired ? Action.DELIVER : Action.RECOVER;
    }

    interface Commit { boolean save(); }

    static void afterCommit(Commit persist,Runnable effects) {
        if (!persist.save()) throw new IllegalStateException("Reminder persistence failed");
        effects.run();
    }

    static void submit(Executor executor,Runnable work,Runnable finish) {
        AtomicBoolean finished = new AtomicBoolean();
        Runnable once = () -> {
            if (finished.compareAndSet(false,true)) finish.run();
        };
        try {
            executor.execute(() -> {
                try { work.run(); }
                finally { once.run(); }
            });
        } catch (RuntimeException rejected) {
            once.run();
            throw rejected;
        }
    }
}
