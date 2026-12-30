// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.io.Serializable;

/** A quote is a finite stock, fixed until the commander leaves the port. */
final class Market implements Serializable {
    private static final long serialVersionUID = 1L;
    Quote broker, fence;
    static final class Quote implements Serializable {
        private static final long serialVersionUID = 1L;
        int system, good, price, remaining;
        boolean buying, illegal;
        String label() {
            return (buying ? "Wanted" : "For sale") + " · " + remaining + " "
                    + Tradeitems.mTradeitems[good].name + " at " + price + " cr. each";
        }
    }

    void clear() { broker = fence = null; }

    static int free(GameState g) {
        return Math.max(0, g.Ship.TotalCargoBays()-g.Ship.FilledCargoBays());
    }

    static void load(GameState g, int good, int n, int cost) {
        if (n <= 0 || cost < 0 || n > free(g)) throw new IllegalArgumentException("Invalid shipment");
        g.Ship.cargo[good] += n;
        g.BuyingPrice[good] += cost;
    }

    static int unload(GameState g, int good, int n) {
        int old = g.Ship.cargo[good];
        if (n <= 0 || n > old) return 0;
        int basis = g.BuyingPrice[good];
        g.Ship.cargo[good] -= n;
        g.BuyingPrice[good] = (int)((long)basis*(old-n)/old);
        return basis-g.BuyingPrice[good];
    }

    static boolean illegal(int i) { return i == FIREARMS || i == NARCOTICS; }

    static int specialty(GameState g, SolarSystem s, java.util.Random r) {
        int best = WATER, score = -1;
        for (int i=0; i<MAXTRADEITEM; i++) {
            if (illegal(i) || g.StandardPrice(i,s.size,s.techLevel,s.politics,s.specialResources) <= 0) continue;
            int weight = r.nextInt(6);
            if (s.specialResources == Tradeitems.mTradeitems[i].cheapResource) weight += 6;
            if (s.techLevel >= Tradeitems.mTradeitems[i].techProduction) weight += 2;
            if (s.controllingGuild == GUILD_MINERS && i == ORE) weight += 5;
            if (weight > score) { score = weight; best = i; }
        }
        return best;
    }

    Quote quote(GameState g, boolean black) {
        Quote q = black ? fence : broker;
        if (q != null && q.system == g.here()) return q;
        q = new Quote();
        q.system = g.here();
        SolarSystem s = g.SolarSystem[q.system];
        q.illegal = black;
        q.good = black ? (g.GetRandom(2)==0 ? NARCOTICS : FIREARMS) : s.economyFocus;
        if (!black && (illegal(q.good) || g.SellPrice[q.good] <= 0)) q.good = WATER;
        q.buying = !black && (g.BuyPrice[q.good] <= 0 || g.GetRandom(2)==0);
        q.remaining = 1+g.GetRandom(black ? 3 : 5);
        int sell = g.SellPrice[q.good], buy = g.BuyPrice[q.good];
        int bonus = Math.max(0,Math.min(8,g.GuildStanding[black?GUILD_PIRATES:GUILD_TRADERS]/5
                + (black ? g.SmugglerHoldLevel : g.TradeNetworkLevel) + g.Ship.TraderSkill()/4));
        if (q.buying) {
            q.price = Math.max(1,sell*(104+bonus)/100);
            if (buy > 0) q.price = Math.min(buy,q.price);
        } else {
            int base = buy>0 ? buy : Tradeitems.mTradeitems[q.good].minTradePrice;
            q.price = Math.max(sell,Math.max(1,base*(black ? 87-bonus : 96-bonus)/100));
        }
        if (black) fence=q; else broker=q;
        return q;
    }

    int limit(GameState g, Quote q) {
        if (q.system != g.here() || q != (q.illegal ? fence : broker)) return 0;
        return Math.min(q.remaining,q.buying ? g.Ship.cargo[q.good]
                : Math.min(Math.max(0,free(g)-g.LeaveEmpty),g.ToSpend()/q.price));
    }

    String exchange(GameState g, Quote q, int n) {
        if (n < 1 || n > limit(g,q)) return "";
        int value = n*q.price;
        if (q.buying) { unload(g,q.good,n); g.Credits += value; }
        else { load(g,q.good,n,value); g.Credits -= value; }
        q.remaining -= n;
        if (q.remaining == 0) g.GuildStanding[q.illegal ? GUILD_PIRATES : GUILD_TRADERS]++;
        return (q.buying ? "Sold " : "Bought ") + n + " " + Tradeitems.mTradeitems[q.good].name
                + " for " + value + " cr.";
    }
}
