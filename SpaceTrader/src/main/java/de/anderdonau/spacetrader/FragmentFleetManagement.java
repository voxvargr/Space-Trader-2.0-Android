// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

public class FragmentFleetManagement extends PortPage {
    boolean yards, captains, orders;
    @Override void draw() {
        if (!fleet.owned()) {
            heading("Second ship");
            button("Used Firefly · 16,000 cr.",()->confirm("Buy Firefly?", "Pulse laser, full tank, 75% hull. Hire a captain separately.",
                    "Buy",()->done(fleet.used(g))));
            button("Keep this ship and buy another",()->{yards=!yards;update();});
            if (yards) yard();
        } else {
            heading(ShipTypes.ShipTypes[fleet.type].name+" · "+Company.ORDERS[fleet.order]);
            line(g.getSystemLabel(fleet.location)+" · Hull "+fleet.hull+"/"+fleet.maxHull+" · Fuel "+fleet.fuel+"/"+fleet.range()
                    +" · "+fleet.bays+" bays\nCaptain "+person(fleet.captain)+" · "+fleet.wage(g)+" cr. per flight day");
            if (fleet.disabled()) {
                line("The captain and ship will be lost after day "+fleet.deadline+".");
                if (fleet.location==g.here()) button("Rescue here",()->done(fleet.rescue(g,false)));
                else chart(fleet.location);
                button("Tow to this port · "+fleet.fee+" cr.",()->confirm("Call tug?", "Tow and stabilize the ship for "+fleet.fee+" cr.",
                        "Pay",()->done(fleet.rescue(g,true))));
            } else if (!fleet.idle()) {
                line("Bound for "+g.getSystemLabel(fleet.destination)+" · day "+fleet.due+" · "+fleet.freight+" Ore · risk "+fleet.risk+"%");
            } else {
                if (fleet.location==g.here()) {
                    if (fleet.serviceCost()>0) button("Repair and fuel · "+fleet.serviceCost()+" cr.",()->done(fleet.service(g)));
                    if (fleet.captain>=0) {
                        button(fleet.escort()?"Leave docked":"Escort flagship",()->{
                            fleet.order=fleet.escort()?Company.DOCK:Company.ESCORT;
                            done(fleet.escort()?"Escort shares combat risk and uses fuel and wages on each jump.":"Ship docked.");
                        });
                    }
                    button(fleet.captain>=0?"Change captain":"Hire captain",()->{captains=!captains;update();});
                    if (captains) {
                        if (g.GetForHire()<0) line("No local candidates.");
                        for (int i=1;i<MAXCREWMEMBER;i++) if (g.canHire(i)) {
                            int id=i;
                            button(candidate(id),()->confirm("Appoint "+person(id)+"?",candidate(id),"Hire",()->{
                                captains=false; done(fleet.hire(g,id));
                            }));
                        }
                    }
                } else chart(fleet.location);
                if (fleet.captain>0) {
                    if (fleet.location!=g.here()) order("Rendezvous",g.here(),false);
                    if (fleet.depot>=0 && fleet.depot!=fleet.location && fleet.depot!=g.here()) order("Return to depot",fleet.depot,false);
                    if (fleet.location==fleet.depot && fleet.ore>0 && !fleet.raided) {
                        button("Haul Ore to a visited port",()->{orders=!orders;update();});
                        if (orders) {
                            int count=0;
                            for (int i=0;i<MAXSOLARSYSTEM;i++) if (i!=fleet.location && g.SolarSystem[i].visited) {
                                order(g.getSystemLabel(i),i,true);
                                count++;
                            }
                            if (count==0) line("Visit another market first.");
                        }
                    }
                }
            }
        }
        depot();
        button("Crew duties",()->go(Main.FRAGMENTS.PERSONNEL_ROSTER));
        if (!v.log.isEmpty()) line(v.log);
    }

    void order(String name,int target,boolean haul) {
        button(name,()->{
            Company.Route r=fleet.plan(g,target,haul);
            if (r==null) { done("No route or buyer available."); return; }
            confirm("Dispatch "+person(fleet.captain)+"?",r.summary(g)
                    +"\nA defeat loses the load. Rescue the ship and captain or pay a tow before their deadline.",
                    "Send",()->{orders=false;done(fleet.send(g,r,haul));});
        });
    }

    void yard() {
        if (!fleet.canRetain(g)) { line("Clear the hold, passengers, tribbles, special cargo and debts first."); return; }
        line("Full yard price. The old ship keeps its equipment. Crew and escape pod move to the new hull.");
        for (int i=0;i<MAXSHIPTYPE;i++) if (fleet.canBuy(g,i)) {
            int id=i;
            String offer=ShipTypes.ShipTypes[id].name+" · "+g.BASESHIPPRICE(i)+" cr.";
            button(offer,()->confirm("Keep "+g.Ship.getType().name+"?", offer+" with an empty hold and no equipment.",
                    "Buy",()->done(fleet.replace(g,id))));
        }
    }

    void depot() {
        heading("Ore depot");
        if (fleet.depot<0) {
            for (StellarBody b:port.bodies) if (b.discovered && (b.type==StellarBody.ORBITAL_STATION
                    || b.type==StellarBody.TRADE_MOON || b.type==StellarBody.ASTEROID_BELT)) {
                button("Lease at "+b.typeName()+" "+b.orbit,()->confirm("Lease for 12,000 cr.?",
                        "25 cr. per working day for up to one Ore. Holds 40. Production stops when full, short of funds or under attack.",
                        "Lease",()->done(fleet.lease(g,b))));
                return;
            }
            line("Discover a station, trade moon or belt to lease a depot.");
            return;
        }
        line(g.getSystemLabel(fleet.depot)+" · site "+fleet.orbit+" · "+fleet.ore+"/40 Ore · 25 cr./day"
                +(fleet.raided?" · Blockade":fleet.shortage?" · Broken drill":fleet.halted?" · Out of funds":""));
        if (g.here()!=fleet.depot) { chart(fleet.depot); return; }
        if (fleet.shortage) {
            if (g.SalvageParts>=2) button("Repair · 2 parts",()->{ g.SalvageParts-=2; fleet.shortage=false; done("Drill repaired."); });
            if (g.Ship.cargo[MACHINERY]>0) button("Repair · 1 Machines",()->{ Market.unload(g,MACHINERY,1); fleet.shortage=false; done("Drill repaired."); });
            line("Requires two parts or one crate of Machines.");
        }
        if (fleet.raided) {
            button("Clear blockade in Local System",()->go(Main.FRAGMENTS.LOCAL_SYSTEM));
            button("Hire guards · 600 cr.",()->{
                if (g.ToSpend()<600) { done("Need 600 cr."); return; }
                g.Credits-=600; fleet.raided=false; done("Guards cleared the lane.");
            });
        }
        if (!fleet.raided && fleet.ore>0 && Market.free(g)>0) button("Load Ore",()->quantity("Load Ore",Math.min(fleet.ore,Market.free(g)),
                n->done(fleet.transfer(g,false,n))));
        if (fleet.ore<Company.STORAGE && g.Ship.cargo[ORE]>0) button("Store Ore",()->quantity("Store Ore",
                Math.min(Company.STORAGE-fleet.ore,g.Ship.cargo[ORE]),n->done(fleet.transfer(g,true,n))));
        if (fleet.ore==0) button("End lease",()->confirm("End lease?", "The fee is nonrefundable.","End lease",
                ()->{ fleet.depot=-1; done("Lease ended."); }));
    }
}
