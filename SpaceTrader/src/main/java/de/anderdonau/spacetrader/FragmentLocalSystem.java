// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

public class FragmentLocalSystem extends PortPage {
    boolean all;

    @Override void draw() {
        int left=3-g.LocalActionClock;
        heading("Local System · "+left+" action"+(left==1?"":"s")+" to next day");
        line(g.getGuildName(port.controllingGuild)+" · "+g.getAlienSpeciesName(port.dominantSpecies)
                +" · Danger "+port.conflictLevel+"/10");
        StellarBody best=null;
        int score=-1, hidden=0;
        boolean market=false, pirates=false;
        for (StellarBody b:port.bodies) {
            if (!b.discovered) { hidden++; continue; }
            market|=b.hasMarket;
            pirates|=b.hasPirates;
            int points=!b.surveyed?1:0;
            if (b.type==StellarBody.ASTEROID_BELT && !b.depleted && Market.free(g)>0) points+=2;
            if (b.hasRuins && !b.surveyed || b.hasDerelict && !b.depleted) points+=5;
            if (jobs.active!=null && jobs.active.dest==g.here() && jobs.active.orbit==b.orbit && !jobs.ready) points+=20;
            if (points>score) { best=b; score=points; }
        }
        if (hidden>0) button("Scan · "+hidden+" unknown",()->work("Scan system",()->v.scan(g)));
        if (v.rescueClue && v.wreck==g.here()) button("Follow survivors' signal",()->work("Recover wreck",()->{
            v.rescueClue=false; v.wreck=-1;
            g.SalvageParts+=3; g.SurveyData+=1;
            return "Flight recorder found. Three spare parts and one survey record.";
        }));
        if (jobs.warrant(g,g.here()) || pirates || (fleet.raided && fleet.depot==g.here())) {
            button(jobs.warrant(g,g.here())?"Hunt wanted pirate":"Clear pirate lane",()->{
                if (g.Ship.TotalWeapons(-1,-1)==0) { done("You need a weapon."); return; }
                confirm("Launch?", "One action. You risk your ship in combat. "+warning(),"Hunt",()->{
                    main.spendLocalTime(1);
                    main.huntPirate();
                });
            });
        }
        if (best!=null && !all && score>0) site(best);
        if (market) {
            deal(v.market.quote(g,false));
            if ((port.controllingGuild==GUILD_PIRATES || port.conflictLevel>=5) && g.GuildStanding[GUILD_PIRATES]>=-2)
                deal(v.market.quote(g,true));
        }
        button(all?"Show recommendation":"Show discovered sites",()->{all=!all;top();});
        if (all) for (StellarBody b:port.bodies) if (b.discovered) site(b);
        if (port.conflictLevel>=4 && g.SurveyData>=2) button("Negotiate safe passage",()->work("Spend two survey records to mediate",()->{
            if (g.SurveyData<2) return "";
            g.SurveyData-=2;
            port.conflictLevel-=2;
            g.GuildStanding[port.controllingGuild]++;
            return "Truce agreed. Danger fell by two.";
        }));
        button("Missions",()->go(Main.FRAGMENTS.MISSIONS));
        button("Fleet and depot",()->go(Main.FRAGMENTS.FLEET_MANAGEMENT));
        if (market) main.saveGame();
    }

    void site(StellarBody b) {
        heading(b.orbit+" · "+b.typeName()+(b.surveyed?" · Charted":""));
        line("Danger "+b.danger+"/10"+(b.hasMarket?" · Market":"")+(b.hasPirates?" · Raiders":"")
                +(b.hasRuins?" · Ruins":"")+(b.depleted?" · Depleted":""));
        if (!b.surveyed) {
            button(b.hasRuins?"Preserve site":"Survey",()->work("Survey site "+b.orbit,()->v.explore(g,b,false)));
            if (b.hasRuins) button("Excavate for the lab",()->work("Excavate site "+b.orbit,()->v.explore(g,b,true)));
        }
        if (!b.depleted && b.hasDerelict) {
            button("Rescue crew",()->work("Save survivors",()->v.extract(g,b,true)));
            button("Strip for parts",()->work("Abandon search and salvage",()->v.extract(g,b,false)));
        } else if (!b.depleted && b.type==StellarBody.ASTEROID_BELT && b.resourceRichness>0) {
            if (Market.free(g)>0) button("Mine Ore",()->work("Mine belt "+b.orbit,()->v.extract(g,b,false)));
            else line("Free a cargo bay to mine.");
        }
    }

    void deal(Market.Quote q) {
        if (q.remaining<=0) return;
        heading(q.illegal?"Fence · Illegal":"Broker");
        line(q.label());
        int limit=v.market.limit(g,q);
        if (!q.illegal) line("Port bid "+g.SellPrice[q.good]+" cr. · "+g.getGuildName(port.controllingGuild));
        if (q.illegal) line(Voyage.hiddenCapacity(g)+" concealed bays. Inspections can still find hidden cargo.");
        if (limit<=0) { line(q.buying?"No matching cargo.":"Check available cash and bays."); return; }
        String verb=q.buying?"Sell":"Buy";
        button(verb+" up to "+limit,()->quantity(verb+" how many?", limit,n->{
            int total=q.price*n;
            int old=g.Ship.cargo[q.good];
            int cost=q.buying?g.BuyingPrice[q.good]-(int)((long)g.BuyingPrice[q.good]*(old-n)/old):0;
            String profit=q.buying?" · Profit "+(total-cost)+" cr.":"";
            work(verb+" "+n+" for "+total+" cr."+profit,()->v.market.exchange(g,q,n));
        }));
    }

    String warning() { return g.LocalActionClock<2?"":"Day advances. "+v.warning(g,1); }
    interface Action { String run(); }
    void work(String title,Action action) {
        confirm(title,"One local action. "+warning(),"Proceed",()->{
            String result=action.run();
            if (result.isEmpty()) done("No change. Check your supplies and cargo space.");
            else done(result+main.spendLocalTime(1));
        });
    }
}
