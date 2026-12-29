package eu.siacs.conversations.services;

/** A local, bounded history of voice calls; timestamps and contact identifiers are not saved. */
final class CallRouteHistory {

    static boolean prefersSpeaker(final String outcomes) {
        return outcomes.length() == 3 && outcomes.chars().filter(c -> c == 'S').count() >= 2;
    }

    static String append(final String outcomes, final boolean usedSpeaker) {
        final String value = outcomes + (usedSpeaker ? "S" : "N");
        return value.substring(Math.max(0, value.length() - 3));
    }

    static final class Sample {
        private long since;
        private long total;
        private long speaker;
        private boolean running;
        private boolean wasSpeaker;
        private boolean sawRoute;

        synchronized void start(final long now, final boolean known, final boolean isSpeaker) {
            if (running) return;
            running = true;
            since = now;
            wasSpeaker = isSpeaker;
            sawRoute = known;
        }

        synchronized void route(final long now, final boolean known, final boolean isSpeaker) {
            if (!running) return;
            accrue(now);
            sawRoute |= known;
            wasSpeaker = isSpeaker;
        }

        synchronized Boolean finish(final long now) {
            if (!running) return null;
            accrue(now);
            running = false;
            return sawRoute && total > 0 ? speaker > total / 2 : null;
        }

        private void accrue(final long now) {
            final long elapsed = Math.max(0, now - since);
            total += elapsed;
            if (wasSpeaker) speaker += elapsed;
            since = Math.max(since, now);
        }
    }
}
