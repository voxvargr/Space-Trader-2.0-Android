// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

public class FragmentShipCustomization extends PortPage {
    private boolean modules;
    private static final String[] REFITS = {"5 bays for a weapon · 4,000 cr.", "5 bays for a shield · 3,500 cr.",
            "5 bays for a gadget · 3,000 cr.", "Weapon to gadget · 2,500 cr.", "Shield to weapon · 3,000 cr.",
            "5 bays for 10 hull · 5,000 cr."};
    private static final String[] BENEFITS = {"More contacts per scan", "More Ore per dig", "Better wreck recovery",
            "Better broker quotes", "Better gunnery", "One more concealed bay"};

    @Override void draw() {
        heading(g.Ship.getType().name+" · Shipyard");
        if (jobs.quantum) button("Claim Quantum lance",()->done(jobs.claim(g,true)));
        if (jobs.aegis) button("Claim Aegis barrier",()->done(jobs.claim(g,false)));
        line("Parts "+g.SalvageParts+" · Data "+g.SurveyData+" · Relics "+g.AlienRelics+" · Exotic matter "+g.ExoticMatter);
        if (g.BountyVouchers>0) button("Redeem "+g.BountyVouchers+" vouchers · 200 cr. each",()->{
            g.Credits+=g.BountyVouchers*200; g.BountyVouchers=0; done("Vouchers redeemed.");
        });
        if (g.Ship.hull<g.Ship.GetHullStrength() && g.SalvageParts>0) button("Repair up to 10 hull · 1 part",()->{
            g.Ship.hull=Math.min(g.Ship.GetHullStrength(),g.Ship.hull+10); g.SalvageParts--; done("Hull patched.");
        });
        if (g.SurveyData>=3) button("Locate an uncharted site · 3 data",this::lead);
        if (g.AlienRelics>0 && port.techLevel>=6) button("Lab exchange · 1 relic for 1 exotic matter",()->{
            g.AlienRelics--; g.ExoticMatter++; done("The lab extracts exotic matter.");
        });
        button(modules?"Show refits":"Show modules",()->{ modules=!modules;top(); });
        if (modules) {
            for (int i=0;i<BENEFITS.length;i++) {
                final int id=i;
                if (g.moduleLevel(i)>=5) line(g.moduleName(i)+" · Max");
                else button(g.moduleName(i)+" "+g.moduleLevel(i)+" · "+BENEFITS[i],
                        ()->confirm("Upgrade module?",g.moduleQuote(id,false),"Upgrade",()->done(g.upgradeModule(id))));
            }
        } else {
            line("Weapons "+g.EffectiveWeaponSlots()+" · Shields "+g.EffectiveShieldSlots()+" · Gadgets "+g.EffectiveGadgetSlots()
                    +" · Hull "+g.Ship.GetHullStrength()+"\nKeep one base cargo bay. Two extra mounts per kind.");
            for (int i=0;i<REFITS.length;i++) {
                final int id=i;
                button(REFITS[i],()->main.ShipCustomizationDirect(id));
            }
        }
        button("Fleet and depot",()->go(Main.FRAGMENTS.FLEET_MANAGEMENT));
    }

    void lead() {
        Routes r=v.routes(g);
        for (int range=1;range<=6;range++) for (int i=0;i<MAXSOLARSYSTEM;i++) {
            if (r.jumps(i)!=range) continue;
            for (StellarBody b:g.SolarSystem[i].bodies) {
                if (b.discovered || !(b.hasRuins || b.hasDerelict)) continue;
                final int dest=i;
                confirm("Buy coordinates?", "Spend 3 survey records to locate a site at "+g.getSystemLabel(i)
                        +" and replace your tracked destination?", "Track",()->{
                    b.discovered=true; g.SurveyData-=3; g.TrackedSystem=dest;
                    g.WarpSystem=r.next(dest); main.WarpSystem=g.SolarSystem[g.WarpSystem];
                    v.report(g.getSystemLabel(dest)+" · "+b.typeName()+" "+b.orbit);
                    go(Main.FRAGMENTS.SHORT_RANGE_CHART);
                });
                return;
            }
        }
        done("No new leads within six jumps.");
    }
}
