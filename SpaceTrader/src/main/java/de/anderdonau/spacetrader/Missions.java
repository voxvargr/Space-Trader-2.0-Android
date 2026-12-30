// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.io.Serializable;

/** The board previews stable terms. Only acceptance touches cargo or starts a timer. */
final class Missions implements Serializable {
    private static final long serialVersionUID = 1L;
    static final String[] TITLES = {"The missing Beetle", "The last warrant", "Two bills of sale",
            "A matter of customs", "The silent drill", "The machine's prayer"};
    static final String[] BRIEF = {
        "A surveyor's ship vanished. Survey the marked contact and find its log.",
        "A raider has been collecting taxes. The authorities object to the competition. Defeat the raider.",
        "Two merchants have bought the same shipment. Carry it to the arbitration hearing.",
        "A fence wants a shipment moved before the police finish counting it.",
        "An ore drill has stopped working. Its miners have started singing. Deliver the replacement parts.",
        "The Old Machine Cult wants the last transmission of a buried machine. Survey the marked contact."
    };
    static final String[] CHOICE = {
        "The crew survived. Publish their charts or keep the wreck's location?",
        "The raider's ledger lists a crooked official. Publish it or trade it for a prototype?",
        "One buyer has a receipt. The other has a much larger purse. Who gets the cargo?",
        "The fence forgot to mention that the crates were stolen. Deliver them or inform customs?",
        "Restart the drill for a share of the Ore, or sell the parts to the foreman?",
        "The lab offers an experimental barrier. The Cult offers cash to keep the machine asleep."
    };
    static final String[] FIRST = {"Publish charts","Expose corruption","Honor receipt","Deliver","Restart drill","Lab refit"};
    static final String[] SECOND = {"Search wreck","Quantum lance","Highest bidder","Inform customs","Sell parts","Seal vault"};
    static final String[] NEWS = {
        "Missing surveyors return. Navigation charts recalled.", "Tax collector turns out to be a pirate.",
        "One shipment sold twice. Accountants investigate.", "Customs discovers a discrepancy of several crates.",
        "Drill starts. Miners stop singing.", "Researchers confirm that the machine was dreaming."
    };

    static final class Offer implements Serializable {
        private static final long serialVersionUID = 1L;
        int from, dest, guild, type, jumps, days, reward, good, count, orbit;
        boolean story;
        int hull, purchase;
        String quarry() {
            return new String[]{"Red Herring","Misfortune","Last Call","Bad Debt"}[dest%4]+" ("+ShipTypes.ShipTypes[hull].name+")";
        }
        boolean freight() { return type == CONTRACT_DELIVERY || type == CONTRACT_SMUGGLE; }
        String title() { return story ? TITLES[guild] : new String[]{"Survey","Priority delivery","Bounty warrant","Quiet cargo"}[type]; }
        String terms(GameState g) {
            String what = freight() ? count + " " + Tradeitems.mTradeitems[good].name + " · " + count + " bay(s)"
                    : type == CONTRACT_SURVEY ? "Survey site " + orbit : "Stop "+quarry()+" on approach or at the hideout. Surrender pays 150 cr. extra.";
            return title() + " · " + g.getGuildName(guild) + "\n" + (story ? BRIEF[guild]+"\n" : "")
                    + g.getSystemLabel(dest) + " · " + jumps + " jump(s) · due day " + (g.Days+days)
                    + "\n" + what + (type == CONTRACT_SMUGGLE ? " · Illegal" : " · Legal")
                    + (purchase>0 ? "\nSupply your own shipment. Here "+purchase+" cr. total." : freight() ? "\nCargo supplied." : "")
                    + "\n" + reward + " cr." + (story ? " plus your choice of reward" : "");
        }
    }

    Offer board, active;
    boolean declined, ready, legacySurvey, quantum, aegis, pumpDone;
    int completed, pump = -1, pumpDue, waterOffer = -2, pumpPay, pumpBid;

    void leave() { board = null; declined = false; waterOffer = -2; }
    void clear() { active = null; ready = legacySurvey = false; }

    Offer offer(GameState g) {
        if (declined || g.ActiveContractType != CONTRACT_NONE) return null;
        if (board != null && board.from == g.here()) return board;
        SolarSystem s = g.SolarSystem[g.here()];
        Offer o = new Offer();
        o.from = g.here();
        o.guild = s.controllingGuild;
        o.story = (completed & (1 << o.guild)) == 0;
        int standing = g.GuildStanding[o.guild];
        if (o.guild == GUILD_PIRATES && standing < -2) return null;
        o.type = o.guild == GUILD_MERCENARIES ? CONTRACT_BOUNTY :
                o.guild == GUILD_PIRATES ? CONTRACT_SMUGGLE :
                (o.guild == GUILD_EXPLORERS || o.guild == GUILD_SCIENTISTS) ? CONTRACT_SURVEY : CONTRACT_DELIVERY;
        o.good = o.type == CONTRACT_SMUGGLE ? (g.GetRandom(2)==0 ? FIREARMS : NARCOTICS)
                : o.guild == GUILD_MINERS ? MACHINERY : Market.illegal(s.economyFocus) ? FOOD : s.economyFocus;
        o.count = o.freight() ? 1+g.GetRandom(3) : 1;
        if (!o.story && o.guild==GUILD_TRADERS && g.BuyPrice[o.good]>0 && s.qty[o.good]>0) {
            o.count=Math.min(o.count,s.qty[o.good]);
            o.purchase=o.count*g.BuyPrice[o.good];
        }
        int range = standing >= 10 ? 6 : standing >= 5 ? 4 : 2;
        Routes r = g.voyage.routes(g);
        int start = g.GetRandom(MAXSOLARSYSTEM);
        for (int k=0; k<MAXSOLARSYSTEM; k++) {
            int i = (start+k)%MAXSOLARSYSTEM;
            int jumps = r.jumps(i);
            SolarSystem d = g.SolarSystem[i];
            if (jumps < 1 || jumps > range || d.special >= 0) continue;
            if (o.purchase>0 && d.techLevel<Tradeitems.mTradeitems[o.good].techUsage) continue;
            if (o.type == CONTRACT_SURVEY) {
                for (StellarBody b : d.bodies) if (!b.surveyed) { o.orbit = b.orbit; break; }
                if (o.orbit == 0) continue;
            }
            o.dest = i;
            o.hull = standing>=10 ? 3 : 1+i%2;
            o.jumps = jumps;
            o.days = jumps + 2 + (o.type == CONTRACT_SURVEY ? 1 : 0);
            o.reward = o.purchase + 200 + 220*jumps + 75*o.count + 30*d.conflictLevel + Math.min(200,Math.max(0,standing*10));
            if (o.type == CONTRACT_SMUGGLE || o.type == CONTRACT_BOUNTY) o.reward += 400;
            board = o;
            return o;
        }
        return null;
    }

    String accept(GameState g, Offer o) {
        if (o == null || o != board || declined || o.from != g.here() || g.ActiveContractType != CONTRACT_NONE)
            return "The offer is no longer available.";
        if (o.freight() && Market.free(g) + (o.purchase>0?g.Ship.cargo[o.good]:0) < o.count) return "Free " + o.count + " bays before accepting.";
        if (o.type == CONTRACT_BOUNTY && g.Ship.TotalWeapons(-1,-1)==0) return "Install a weapon first.";
        if (o.freight() && o.purchase==0) Market.load(g,o.good,o.count,0);
        active = o;
        board = null;
        declined = true;
        g.ActiveContractType = o.type;
        g.ActiveContractDestination = o.dest;
        g.ActiveContractDeadline = g.Days + o.days;
        g.ActiveContractReward = o.reward;
        g.ActiveContractAmount = o.count;
        g.ActiveContractRequired = o.count;
        g.ActiveContractGuild = o.guild;
        g.ActiveContractCargo = o.good;
        g.ActiveContractProgress = 0;
        return "Accepted. " + objective(g);
    }

    String objective(GameState g) {
        if (active == null) return g.activeContractObjectiveLine();
        String place = g.getSystemLabel(active.dest);
        if (ready) return "Resolve " + active.title() + " at " + place + ".";
        if (active.type == CONTRACT_SURVEY) return "Survey " + place + " site " + active.orbit + ".";
        if (active.type == CONTRACT_BOUNTY) return "Stop " + active.quarry() + " near " + place + ".";
        return "Deliver " + active.count + " " + Tradeitems.mTradeitems[active.good].name + " to " + place + ".";
    }

    void arrive(GameState g) {
        if (legacySurvey && g.here()==g.ActiveContractDestination) ensureLegacySites(g);
        if (active != null && g.here() == active.dest && active.type == CONTRACT_SURVEY)
            g.SolarSystem[g.here()].bodies[active.orbit-1].discovered = true;
    }

    String arrival(GameState g) {
        if (g.ActiveContractType == CONTRACT_NONE || g.here()!=g.ActiveContractDestination) return "";
        if (g.Days>g.ActiveContractDeadline) return g.failGuildContract("The deadline has passed.");
        if (g.ActiveContractType == CONTRACT_DELIVERY || g.ActiveContractType == CONTRACT_SMUGGLE) {
            int good = g.ActiveContractCargo, n = g.ActiveContractAmount;
            if (good<0 || good>=MAXTRADEITEM || n<=0 || g.Ship.cargo[good]<n) return g.failGuildContract("The shipment is missing.");
            if (active != null && active.story) ready = true;
            else {
                Market.unload(g,good,n);
                return g.completeGuildContract("Shipment delivered.");
            }
        }
        return objective(g);
    }

    void ensureLegacySites(GameState g) {
        int sites=0;
        for (StellarBody b:g.SolarSystem[g.ActiveContractDestination].bodies) if (!b.surveyed) sites++;
        if (sites<=0) {
            g.clearGuildContract();
            g.voyage.report("The guild withdrew an already-charted survey without penalty.");
        } else g.ActiveContractRequired=Math.min(g.ActiveContractRequired,g.ActiveContractProgress+sites);
    }

    String survey(GameState g, StellarBody b) {
        if (active != null && active.orbit != b.orbit) return "";
        return progress(g,CONTRACT_SURVEY);
    }

    boolean warrant(GameState g, int dest) {
        return !ready && g.ActiveContractType==CONTRACT_BOUNTY && g.ActiveContractDestination==dest;
    }

    boolean matches(GameState g) {
        return warrant(g, g.voyage.travelPending ? g.WarpSystem : g.here()) &&
                (active==null || g.Opponent.type==active.hull);
    }

    String progress(GameState g, int type) {
        int place = type == CONTRACT_BOUNTY && g.voyage.travelPending ? g.WarpSystem : g.here();
        if (type==CONTRACT_BOUNTY && !matches(g)) return "";
        if (ready || g.ActiveContractType!=type || place!=g.ActiveContractDestination
                || g.Days>g.ActiveContractDeadline) return "";
        if (++g.ActiveContractProgress < g.ActiveContractRequired) return " " + objective(g);
        if (active != null && active.story) {
            ready = true;
            return " Decision waiting on the Mission Board.";
        }
        return " " + g.completeGuildContract("Objective complete.");
    }

    String resolve(GameState g, boolean first) {
        if (active==null || !ready || g.here()!=active.dest || g.Days>g.ActiveContractDeadline) return "";
        int guild = active.guild;
        if (active.freight()) {
            if (g.Ship.cargo[active.good]<active.count) return g.failGuildContract("The shipment is missing.");
            Market.unload(g,active.good,active.count);
        }
        String extra;
        switch (guild) {
            case GUILD_EXPLORERS:
                if (first) { g.SurveyData += 6; extra = "Six survey records."; }
                else { g.voyage.rescueClue=true; g.voyage.wreck=g.here(); extra = "Wreck coordinates in Local System."; }
                break;
            case GUILD_MERCENARIES:
                if (first) { g.PoliceRecordScore += 3; g.Credits += 3000; extra = "Clean record bonus, 3,000 cr."; }
                else { quantum = true; extra = "Collect the Quantum lance at the shipyard."; }
                break;
            case GUILD_TRADERS:
                if (first) { g.GuildStanding[guild] += 4; extra = "Trade League standing +4."; }
                else { g.Credits += 1800; g.GuildStanding[guild] -= 8; extra = "1,800 cr. The League objects."; }
                break;
            case GUILD_PIRATES:
                if (first) { g.Credits+=1200; extra = "The fence adds 1,200 cr."; }
                else { g.GuildStanding[guild]=Math.min(-8,g.GuildStanding[guild]-12); g.PoliceRecordScore+=3; extra = "The police thank you. The fence closes."; }
                break;
            case GUILD_MINERS:
                if (first) {
                    int n = Math.min(5,Market.free(g));
                    if (n>0) Market.load(g,ORE,n,0);
                    g.SalvageParts += 5-n;
                    extra = n+" Ore and "+(5-n)+" spare parts.";
                } else { g.Credits+=950; extra="The foreman pays 950 cr."; }
                break;
            default:
                if (first) { aegis=true; extra="Collect the Aegis barrier at the shipyard."; }
                else { g.Credits+=4500; g.AlienRelics++; extra="4,500 cr. and one relic."; }
        }
        completed |= 1 << guild;
        g.voyage.news(NEWS[guild]+" "+extra);
        return g.completeGuildContract(extra);
    }

    String claim(GameState g,boolean weapon) {
        int[] mounts=weapon?g.Ship.weapon:g.Ship.shield;
        int limit=weapon?g.EffectiveWeaponSlots():g.EffectiveShieldSlots();
        if (!(weapon?quantum:aegis)) return "";
        for (int i=0;i<limit;i++) if (mounts[i]<0) {
            if (weapon) {
                mounts[i]=QUANTUMLANCEWEAPON;
                quantum=false;
            } else {
                mounts[i]=5;
                g.Ship.shieldStrength[i]=Shields.mShields[5].power;
                aegis=false;
            }
            return "Prototype installed.";
        }
        return "Free a mount first. Your reward will wait.";
    }

    int water(GameState g) {
        if (pumpDone || pump>=0 || g.BuyPrice[MACHINERY]<=0 || g.SolarSystem[g.here()].qty[MACHINERY]<=0) return -1;
        if (waterOffer != -2) return waterOffer;
        Routes routes = g.voyage.routes(g);
        waterOffer = -1;
        for (int i=0;i<MAXSOLARSYSTEM;i++) {
            SolarSystem s=g.SolarSystem[i];
            if (routes.jumps(i)!=1 || s.special>=0 || s.techLevel<3 ||
                    (s.status!=UNEVENTFUL && s.status!=DROUGHT)) continue;
            waterOffer=i;
            pumpBid=Math.max(1200,g.BuyPrice[MACHINERY]+350);
            break;
        }
        return waterOffer;
    }

    void signWater(GameState g) {
        if (water(g)<0) return;
        pump = waterOffer; pumpDue = g.Days+3; pumpPay = pumpBid;
        g.SolarSystem[pump].status = DROUGHT;
        g.voyage.news(g.getSystemLabel(pump)+" Water Board meets for third time. Still no water.");
    }

    void day(GameState g) {
        if (pump>=0 && g.Days>pumpDue) finishWater(g,false);
    }

    String finishWater(GameState g, boolean success) {
        if (pump<0) return "";
        if (success) {
            if (g.here()!=pump || g.Ship.cargo[MACHINERY]<1 || g.Days>pumpDue) return "";
            Market.unload(g,MACHINERY,1);
            g.Credits+=pumpPay;
        }
        g.SolarSystem[pump].status=UNEVENTFUL;
        if (g.here()==pump) {
            g.reprice(WATER,pump);
            if (g.voyage.market.broker!=null && g.voyage.market.broker.good==WATER) g.voyage.market.broker.remaining=0;
        }
        pump=-1;
        pumpDone=true;
        String s=success ? "Water Board dissolved. Water now available. Paid "+pumpPay+" cr." : "Water Board hires another captain.";
        g.voyage.news(s);
        return s;
    }
}
