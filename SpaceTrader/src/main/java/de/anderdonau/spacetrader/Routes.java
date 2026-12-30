// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.util.Arrays;

/** Shortest legal flights after refueling at each port. Wormholes are directed. */
final class Routes {
    static final int FAR = 10000;
    private int[][] edges;
    private int range;
    private int origin = -1;
    private final int[] distance = new int[MAXSOLARSYSTEM];
    private final int[] first = new int[MAXSOLARSYSTEM];

    void from(GameState g, int src, int fuel) {
        if (edges == null || range != fuel) {
            edges = new int[MAXSOLARSYSTEM][];
            range = fuel;
            origin = -1;
            int[] tmp = new int[MAXSOLARSYSTEM];
            for (int a = 0; a < edges.length; a++) {
                int n = 0;
                for (int b = 0; b < edges.length; b++) {
                    if (a != b && (g.RealDistance(g.SolarSystem[a], g.SolarSystem[b]) <= fuel
                            || g.WormholeExists(a, b))) tmp[n++] = b;
                }
                edges[a] = Arrays.copyOf(tmp, n);
            }
        }
        if (origin == src) return;
        origin = src;
        Arrays.fill(distance, FAR);
        int[] queue = new int[MAXSOLARSYSTEM];
        distance[src] = 0;
        first[src] = queue[0] = src;
        int count = 1;
        for (int i = 0; i < count; i++) {
            int here = queue[i];
            for (int next : edges[here]) {
                if (distance[next] != FAR) continue;
                queue[count++] = next;
                distance[next] = distance[here] + 1;
                first[next] = here == src ? next : first[here];
            }
        }
    }

    int jumps(int target) { return distance[target]; }
    int next(int target) { return distance[target] == FAR ? -1 : first[target]; }

    // Place dispatches backwards from their destination so one-way links count correctly.
    static int dispatch(GameState g, int dest, int days) {
        int[] d = new int[MAXSOLARSYSTEM], queue = new int[MAXSOLARSYSTEM];
        Arrays.fill(d, FAR);
        d[dest] = 0;
        queue[0] = dest;
        int n = 1, chosen = -1, best = Integer.MAX_VALUE;
        for (int p = 0; p < n; p++) {
            int b = queue[p];
            if (d[b] >= days) continue;
            for (int a = 0; a < MAXSOLARSYSTEM; a++) {
                if (d[a] != FAR || (g.RealDistance(g.SolarSystem[a], g.SolarSystem[b]) > 17
                        && !g.WormholeExists(a,b))) continue;
                d[a] = d[b]+1;
                queue[n++] = a;
                if (g.SolarSystem[a].special >= 0 || a == GEMULONSYSTEM || a == DALEDSYSTEM
                        || a == NIXSYSTEM || a == OGSYSTEM) continue;
                int score = Math.abs(70 - g.RealDistance(g.SolarSystem[a],g.SolarSystem[dest]));
                if (score < best) { chosen = a; best = score; }
            }
        }
        return chosen;
    }
}
