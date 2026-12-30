// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.io.Serializable;

/** Persistent state shared by the port, route and encounter screens. */
public final class Voyage implements Serializable {
    private static final long serialVersionUID = 1L;
    final Missions jobs = new Missions();
    final Company company = new Company();
    final Combat combat = new Combat();
    final Market market = new Market();
    int incidentClick, inspection = -1, localHunt = -1, wreck = -1;
    boolean rescueClue, travelPending;
    String headline = "", log = "", flightLog = "";
    private transient Routes routes;

    Routes routes(GameState g) {
        if (routes == null) routes = new Routes();
        routes.from(g, g.here(), g.Ship.GetFuelTanks());
        return routes;
    }

    void report(String s) {
        if (s == null || s.isEmpty()) return;
        log = (log.isEmpty() ? "" : log + "\n") + s;
        if (log.length() > 1100) log = log.substring(log.indexOf('\n') + 1);
    }

    void news(String s) {
        headline = s;
        report(s);
    }

    void depart(GameState g) {
        incidentClick = 1 + g.GetRandom(20);
        flightLog = "";
        travelPending = true;
        localHunt = -1;
        market.clear();
        jobs.leave();
    }

    boolean rollAt(int click) {
        if (click <= 0 || click != incidentClick) return false;
        incidentClick = 0;
        return true;
    }

    void arrive(GameState g) {
        travelPending = false;
        incidentClick = 0;
        company.arrive(g);
        jobs.arrive(g);
    }

    void tick(GameState g) {
        company.day(g);
        jobs.day(g);
        if (g.ActiveContractType != CONTRACT_NONE && g.Days > g.ActiveContractDeadline)
            report(g.failGuildContract("The deadline has passed."));
    }

    String due(GameState g,int dest) {
        int due = Integer.MAX_VALUE;
        if (company.disabled() && company.location==dest) due=company.deadline;
        if (jobs.pump==dest) due=Math.min(due,jobs.pumpDue);
        if (g.ActiveContractType!=CONTRACT_NONE && dest==g.ActiveContractDestination) due=Math.min(due,g.ActiveContractDeadline);
        if (dest==GEMULONSYSTEM && g.InvasionStatus>0 && g.InvasionStatus<=7) due=Math.min(due,g.Days+7-g.InvasionStatus);
        if (dest==DALEDSYSTEM && g.ExperimentStatus>0 && g.ExperimentStatus<=11) due=Math.min(due,g.Days+11-g.ExperimentStatus);
        return due==Integer.MAX_VALUE?"":" · due day "+due;
    }

    String warning(GameState g, int days) {
        String s = "";
        if (company.disabled() && g.Days + days > company.deadline)
            s += "This will permanently cost you the ship and captain. Rescue or tow them first.\n";
        if (g.ActiveContractType != CONTRACT_NONE && g.Days + days > g.ActiveContractDeadline)
            s += "Your guild contract will expire.\n";
        if (jobs.pump >= 0 && g.Days + days > jobs.pumpDue) s += "The Water Board will hire another trader.\n";
        if (g.InvasionStatus > 0 && g.InvasionStatus < 8 && g.InvasionStatus + days >= 8)
            s += "Gemulon will be invaded.\n";
        if (g.ExperimentStatus > 0 && g.ExperimentStatus < 12 && g.ExperimentStatus + days >= 12)
            s += "Dr. Fehler will start the experiment.\n";
        if (g.ReactorStatus > 0 && g.ReactorStatus < 20 && g.ReactorStatus + days >= 20)
            s += "The reactor will run out of fuel.\n";
        return s;
    }

    void restore(GameState g, boolean legacy) {
        g.EncounterPlayerFleetSize=g.getPlayerTravelFleetSize();
        if (legacy) {
            if (g.ActiveContractType!=CONTRACT_NONE &&
                    (g.ActiveContractDestination<0 || g.ActiveContractDestination>=MAXSOLARSYSTEM ||
                            ((g.ActiveContractType==CONTRACT_DELIVERY || g.ActiveContractType==CONTRACT_SMUGGLE)
                                    && (g.ActiveContractCargo<0 || g.ActiveContractCargo>=MAXTRADEITEM))))
                g.clearGuildContract();
            // Honor already accepted deliveries. Do not create phantom contraband.
            if (g.ActiveContractType == CONTRACT_SMUGGLE && g.ActiveContractCargo >= 0
                    && g.Ship.cargo[g.ActiveContractCargo] < g.ActiveContractAmount) {
                g.clearGuildContract();
                report("The guild recalled a shipment with an incomplete manifest. No penalty.");
            }
            if (g.currentState == Main.FRAGMENTS.ENCOUNTER) travelPending = true;
            if (g.ActiveContractType == CONTRACT_SURVEY) {
                jobs.legacySurvey = true;
                jobs.ensureLegacySites(g);
            }
            if (g.WildStatus != 2 && g.Mercenary[MAXCREWMEMBER-1].curSystem == 255)
                g.Mercenary[MAXCREWMEMBER-1].curSystem = -1;
        }
        for (int i=0; i<MAXTRADEITEM; i++)
            if (g.Ship.cargo[i] <= 0) g.BuyingPrice[i] = 0;
        if (g.currentState == Main.FRAGMENTS.ENCOUNTER) {
            g.AutoAttack = g.AutoFlee = false;
            if (g.Opponent.hull <= 0 && g.Clicks > 0) travelPending = true;
        }
    }

    static int hiddenCapacity(GameState g) {
        return (g.Ship.HasGadget(SMUGGLERHOLD) ? 2 : 0) + Math.max(0, g.SmugglerHoldLevel-1);
    }

    boolean detected(GameState g) {
        int qty = g.Ship.cargo[FIREARMS] + g.Ship.cargo[NARCOTICS];
        if (qty == 0) return false;
        if (qty > hiddenCapacity(g)) return true;
        if (inspection < 0) inspection = g.GetRandom(100);
        return inspection < 10 + 5 * Politics.mPolitics[g.SolarSystem[g.WarpSystem].politics].strengthPolice;
    }

    String scan(GameState g) {
        SolarSystem sys = g.SolarSystem[g.here()];
        int found = 0, limit = 1 + g.ScannerLevel + g.Ship.PilotSkill()/4 + (g.Ship.HasGadget(SENSORANALYZER)?2:0);
        for (StellarBody b : sys.bodies) {
            if (b.discovered) continue;
            b.discovered = true;
            if (++found >= limit) break;
        }
        if (found == 0) return "";
        g.SurveyData += found;
        g.GuildStanding[GUILD_EXPLORERS]++;
        return found + " new contacts. Survey data +" + found + ".";
    }

    String explore(GameState g, StellarBody b, boolean excavate) {
        if (!b.discovered || b.surveyed) return "";
        b.surveyed = true;
        SolarSystem s = g.SolarSystem[g.here()];
        int fee = 50 + s.discoveryValue + g.Ship.PilotSkill()*10 + 20*g.ScannerLevel;
        String result;
        if (b.hasRuins && excavate) {
            g.AlienRelics++;
            if (b.anomalyLevel + g.ScannerLevel >= 8) g.ExoticMatter++;
            g.GuildStanding[GUILD_SCIENTISTS] += 2;
            result = "The lab accepts one relic.";
        } else {
            g.SurveyData += 1 + g.ScannerLevel/2;
            g.GuildStanding[GUILD_EXPLORERS]++;
            if (b.hasRuins) {
                g.GuildStanding[GUILD_EXPLORERS] += 2;
                news("Local shrine spared. The Old Machine Cult thanks " + g.NameCommander + ".");
            }
            result = "Charts filed.";
        }
        g.Credits += fee;
        return result + " " + fee + " cr." + jobs.survey(g,b) + hazard(g,b,g.ScannerLevel);
    }

    String extract(GameState g, StellarBody b, boolean rescue) {
        if (!b.discovered || b.depleted || (!b.hasDerelict && b.resourceRichness<=0) || (!b.hasDerelict && b.type != StellarBody.ASTEROID_BELT)) return "";
        boolean wreckage = b.hasDerelict;
        int level = wreckage ? g.SalvageDroneLevel : g.MiningRigLevel;
        int output = 1 + g.GetRandom(Math.max(1,b.resourceRichness + level))
                + (g.Ship.HasGadget(DRONECONTROL)?2:0);
        String result;
        if (wreckage && rescue) {
            g.ReputationScore += 2;
            g.GuildStanding[GUILD_EXPLORERS] += 3;
            news("Missing crew found alive by " + g.NameCommander + ". The owners ask about the ship.");
            result = "Survivors rescued. Reputation +2.";
        } else if (wreckage) {
            g.SalvageParts += output;
            result = "Recovered " + output + " spare parts.";
        } else {
            int loaded = Math.min(Market.free(g),output);
            if (loaded <= 0) return "";
            Market.load(g, ORE, loaded, 0);
            g.GuildStanding[GUILD_MINERS]++;
            b.resourceRichness = Math.max(0,b.resourceRichness-loaded);
            result = "Loaded " + loaded + " Ore.";
        }
        b.depleted = wreckage || b.resourceRichness == 0;
        return result + hazard(g,b,level);
    }

    private String hazard(GameState g, StellarBody b, int level) {
        int risk = b.danger*6 - g.Ship.PilotSkill()*2 - level*3;
        if (g.GetRandom(100)>=risk || (g.DebugEnabled && g.DebugGodHull)) return "";
        int damage = Math.min(g.Ship.hull-1,1+g.GetRandom(10));
        g.Ship.hull -= damage;
        return " Hull lost " + damage + ".";
    }
}
