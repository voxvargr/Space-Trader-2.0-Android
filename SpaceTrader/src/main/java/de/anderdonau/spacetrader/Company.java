// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.io.Serializable;

/** A single physical tender and ore depot. Time only passes with game days. */
final class Company implements Serializable {
    private static final long serialVersionUID = 1L;
    static final int DOCK = 0, ESCORT = 1, HAUL = 2, RETURN = 3, DISABLED = 4;
    static final int LEASE = 12000, UPKEEP = 25, STORAGE = 40, USED_PRICE = 16000;
    static final String[] ORDERS = {"Docked","Escort","Haul","Return","Disabled"};
    int type=-1, location=-1, captain=-1, order, destination=-1, home=-1, fuel, hull, maxHull, bays;
    int[] weapons, shields, gadgets;
    int depot=-1, orbit, ore, basis, freight, cargoCost, deadline, risk, fee, due, quote;
    boolean halted, shortage, raided;
    boolean[] lost = new boolean[MAXCREWMEMBER+1];

    boolean owned() { return type >= 0; }
    boolean escort() { return owned() && order == ESCORT && captain > 0; }
    boolean disabled() { return order == DISABLED; }
    boolean idle() { return order == DOCK || order == ESCORT; }
    boolean unavailable(int i) { return i==captain || lost[i]; }
    int wage(GameState g) { return captain > 0 ? g.MercenaryPriceHire(captain) : 0; }
    int range() {
        int base = ShipTypes.ShipTypes[type].fuelTanks;
        for (int item:gadgets) if (item==FUELCOMPACTOR) return Math.max(18,base+4);
        return base;
    }
    int firepower() {
        int n=0;
        if (weapons!=null) for (int w:weapons) if (w>=0) n+=Weapons.mWeapons[w].power;
        return n;
    }
    int value() {
        if (!owned()) return 0;
        int value=ShipTypes.ShipTypes[type].price*3/4;
        for(int i:weapons) if(i>=0) value+=Weapons.mWeapons[i].price*3/4;
        for(int i:shields) if(i>=0) value+=Shields.mShields[i].price*3/4;
        for(int i:gadgets) if(i>=0) value+=Gadgets.mGadgets[i].price*3/4;
        return (int)((long)value*hull/Math.max(1,maxHull));
    }

    boolean canRetain(GameState g) {
        return !owned() && g.Debt==0 && g.Ship.FilledCargoBays()==0 && g.Ship.tribbles==0
                && g.JaporiDiseaseStatus!=1 && !g.ArtifactOnBoard && g.WildStatus!=1 && g.JarekStatus!=1
                && !(g.ReactorStatus>0 && g.ReactorStatus<21);
    }

    boolean canBuy(GameState g,int id) {
        if (id<0 || id>=MAXSHIPTYPE || id==g.Ship.type) return false;
        ShipTypes.ShipType t=ShipTypes.ShipTypes[id];
        for (int i=t.crewQuarters; i<MAXCREW; i++) if (g.Ship.crew[i]>=0) return false;
        return g.SolarSystem[g.here()].techLevel>=t.minTechLevel;
    }

    String replace(GameState g,int id) {
        if (!canRetain(g) || !canBuy(g,id) || g.ToSpend()<g.BASESHIPPRICE(id)) return "Check price, passengers and crew.";
        retain(g);
        g.ShipPrice[id]=g.BASESHIPPRICE(id);
        g.BuyShip(id);
        g.DetermineShipPrices();
        g.RecalculateBuyPrices(g.here());
        return "Old ship docked. Hire a captain here.";
    }

    int shieldCount() {
        int count=0;
        for (int s:shields) if (s>=0) count++;
        return count;
    }
    void retain(GameState g) {
        Ship s=g.Ship;
        type=s.type; home=location=g.here(); fuel=s.GetFuel(); hull=s.hull;
        maxHull=s.GetHullStrength(); bays=s.TotalCargoBays();
        weapons=s.weapon.clone(); shields=s.shield.clone(); gadgets=s.gadget.clone();
    }

    String used(GameState g) {
        if (owned() || g.Debt>0 || g.ToSpend()<USED_PRICE) return "Need 16,000 cr. and no outstanding loan.";
        g.Credits-=USED_PRICE;
        type=2; location=home=g.here();
        weapons=new int[]{PULSELASERWEAPON};
        shields=new int[0]; gadgets=new int[0];
        maxHull=ShipTypes.ShipTypes[type].hullStrength;
        hull=maxHull*3/4; fuel=range(); bays=ShipTypes.ShipTypes[type].cargoBays;
        return "Used Firefly purchased. Hire a captain here.";
    }

    String hire(GameState g,int who) {
        if (!owned() || location!=g.here() || !idle() || who<=0 || !g.canHire(who))
            return "That captain is unavailable.";
        if (captain>0) g.Mercenary[captain].curSystem=location;
        captain=who;
        g.Mercenary[who].curSystem=-1;
        return "Captain hired for "+wage(g)+" cr. per flight day.";
    }

    int serviceCost() {
        ShipTypes.ShipType t=ShipTypes.ShipTypes[type];
        return (range()-fuel)*t.costOfFuel + (maxHull-hull)*t.repairCosts;
    }

    String service(GameState g) {
        if (!owned() || !idle() || location!=g.here()) return "Meet the ship in port.";
        int cost=serviceCost();
        if (g.ToSpend()<cost) return "Insufficient cash.";
        g.Credits-=cost; fuel=range(); hull=maxHull;
        return "Ship serviced for "+cost+" cr.";
    }

    int leg(GameState g, int a, int b) {
        return g.WormholeExists(a,b)?0:g.RealDistance(g.SolarSystem[a],g.SolarSystem[b]);
    }

    String escortBlock(GameState g,boolean singularity) {
        if (!escort()) return "";
        if (location!=g.here() || singularity || fuel<leg(g,g.here(),g.WarpSystem))
            return "Your escort cannot follow. Refuel or leave it docked.";
        int tax=g.WormholeExists(g.here(),g.WarpSystem)?25*ShipTypes.ShipTypes[type].costOfFuel:0;
        int need=g.MercenaryMoney()+g.InsuranceMoney()+g.WormholeTax(g.here(),g.SolarSystem[g.WarpSystem])+tax+wage(g);
        return g.Credits>=need ? "" : "Need "+need+" cr. including escort wages and tax.";
    }
    void depart(GameState g) {
        if (!escort()) return;
        fuel-=leg(g,g.here(),g.WarpSystem);
        g.Credits-=wage(g)+(g.WormholeExists(g.here(),g.WarpSystem)?25*ShipTypes.ShipTypes[type].costOfFuel:0);
        location=g.WarpSystem;
    }
    void arrive(GameState g) {
        if (escort()) location=g.here();
        if (disabled() && location==g.here()) g.voyage.report("Your captain is here. Open Fleet to rescue them.");
    }

    int serviceRisk(GameState g,int target,int jumps,int load) {
        SolarSystem s=g.SolarSystem[target];
        CrewMember c=g.Mercenary[captain];
        return Math.max(2,Math.min(75,6+jumps*3+s.conflictLevel*3+load/3
                +(maxHull-hull)*40/maxHull-c.pilot-c.fighter-c.engineer/2-firepower()/10-shieldCount()*2));
    }

    static final class Route {
        int dest, duration, cost, lossRisk, qty, unitPrice, lastFuel;
        String summary(GameState g) {
            return g.getSystemLabel(dest)+" · "+duration+" days · "+cost+" cr. fuel, tolls and wages"
                    +"\n"+lossRisk+"% risk of disablement"
                    +(qty>0 ? " · "+qty+" Ore · buyer pays "+(qty*unitPrice)+" cr." : "");
        }
    }

    Route plan(GameState g,int target,boolean haul) {
        if (!idle() || captain<1 || target<0 || target>=MAXSOLARSYSTEM || target==location
                || hull<=1 || (haul && (depot!=location || ore<=0 || freight!=0))) return null;
        Routes graph = new Routes();
        graph.from(g,location,range());
        int days=graph.jumps(target);
        if (days==Routes.FAR) return null;
        Route r=new Route();
        r.dest=target; r.duration=days; r.qty=haul?Math.min(ore,bays):0;
        SolarSystem s=g.SolarSystem[target];
        if (haul) {
            if (raided || !s.visited) return null;
            r.unitPrice=g.StandardPrice(ORE,s.size,s.techLevel,s.politics,s.specialResources)
                    *g.localEconomyPriceModifier(target,ORE)/100;
            r.unitPrice=r.unitPrice*(95+g.Mercenary[captain].trader)/100;
            if (r.unitPrice<=0) return null;
        }
        int pos=location, cost=0, price=ShipTypes.ShipTypes[type].costOfFuel;
        for (int n=0;n<days;n++) {
            graph.from(g,pos,range());
            int next=graph.next(target);
            int distance=leg(g,pos,next);
            cost+=price*(range()-(n==0?fuel:r.lastFuel)+(g.WormholeExists(pos,next)?25:0));
            r.lastFuel=range()-distance;
            pos=next;
        }
        r.cost=cost+days*wage(g);
        r.lossRisk=serviceRisk(g,target,days,r.qty);
        return r;
    }

    String send(GameState g,Route preview,boolean haul) {
        Route r=plan(g,preview.dest,haul);
        if (r==null || r.cost!=preview.cost || r.qty!=preview.qty || g.ToSpend()<r.cost) return "Check the order and your cash.";
        g.Credits-=r.cost; fuel=r.lastFuel;
        due=g.Days+r.duration; destination=r.dest; risk=r.lossRisk; quote=r.unitPrice;
        order=haul?HAUL:RETURN;
        if (haul) {
            freight=r.qty; cargoCost=basis*freight/ore;
            basis-=cargoCost; ore-=freight;
        }
        return "Dispatched. Expected day "+due+".";
    }

    void disable(GameState g,int at) {
        if (!owned() || disabled() || captain<=0) return;
        location=at; order=DISABLED; hull=1; freight=cargoCost=0;
        int jumps=g.voyage.routes(g).jumps(location);
        if (g.voyage.travelPending) {
            Routes incoming=new Routes();
            incoming.from(g,g.WarpSystem,g.Ship.GetFuelTanks());
            jumps=incoming.jumps(location);
        }
        if (jumps==Routes.FAR) jumps=7; // A paid tug remains available when stranded.
        deadline=g.Days+Math.max(5,jumps+3);
        fee=500+Math.min(50,jumps)*100;
        g.voyage.news("Mayday at "+g.getSystemLabel(at)+"! Rescue or tow by day "+deadline
                +" or lose the ship and captain.");
    }

    String rescue(GameState g,boolean tow) {
        if (!disabled() || g.Days>deadline) return "No active distress call.";
        if (tow && g.ToSpend()<fee) return "Need "+fee+" cr. for a tow.";
        if (!tow && location!=g.here()) return "Fly to the distress beacon first.";
        if (tow) g.Credits-=fee;
        location=g.here(); order=DOCK; deadline=0; hull=Math.max(2,maxHull/5);
        g.voyage.news("Captain rescued. The ship needs repairs.");
        return "The captain and ship are safe.";
    }

    String lease(GameState g, StellarBody body) {
        if (depot>=0 || !body.discovered || !(body.type==StellarBody.ORBITAL_STATION
                || body.type==StellarBody.TRADE_MOON || body.type==StellarBody.ASTEROID_BELT))
            return "No lease available here.";
        if (g.ToSpend()<LEASE) return "Need 12,000 cr.";
        g.Credits-=LEASE; depot=g.here(); orbit=body.orbit;
        halted=shortage=raided=false;
        g.voyage.news("Ore depot opens at "+g.getSystemLabel(depot)+".");
        return "Lease signed.";
    }

    String transfer(GameState g,boolean deposit,int amount) {
        if (raided && !deposit) return "Clear the blockade first.";
        if (depot!=g.here() || amount<=0) return "Visit the depot.";
        if (deposit) {
            if (ore+amount>STORAGE || amount>g.Ship.cargo[ORE]) return "Check the load.";
            basis+=Market.unload(g,ORE,amount); ore+=amount;
        } else {
            if (amount>ore || Market.free(g)<amount) return "Check the hold.";
            int cost=basis*amount/ore;
            Market.load(g,ORE,amount,cost); basis-=cost; ore-=amount;
        }
        return "Transferred "+amount+" Ore.";
    }

    void day(GameState g) {
        if (disabled()) {
            if (g.Days>deadline) {
                lost[captain]=true;
                g.Mercenary[captain].curSystem=-1;
                captain=type=location=-1; order=DOCK; deadline=0;
                g.voyage.news("Distress beacon silent. Your captain and ship are lost.");
            } else if (deadline-g.Days<=2) g.voyage.report("Rescue due day "+deadline+"!");
        } else if ((order==HAUL || order==RETURN) && g.Days>=due) {
            if (g.GetRandom(100)<risk) disable(g,destination);
            else {
                location=destination; order=DOCK;
                hull=Math.max(2,hull-g.GetRandom(1+risk/4));
                int earned=quote*freight; g.Credits+=earned;
                freight=cargoCost=0;
                g.voyage.news("Captain docked at "+g.getSystemLabel(location)+". Received "+earned+" cr.");
            }
        }
        if (depot<0 || shortage || raided || ore>=STORAGE) return;
        if (g.ToSpend()<UPKEEP) {
            if (!halted) g.voyage.report("Depot idle. Upkeep is due.");
            halted=true; return;
        }
        halted=false; g.Credits-=UPKEEP;
        int roll=g.GetRandom(100);
        if (roll<2) {
            shortage=true;
            g.voyage.news("Depot drill broken. Bring Machines or two spare parts.");
        } else if (roll<2+g.SolarSystem[depot].conflictLevel/3) {
            raided=true;
            g.voyage.news("Pirates blockade your depot. Clear the lane or hire guards.");
        } else ore=Math.min(STORAGE,ore+1);
    }
}
