// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import java.util.*;
import java.io.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static de.anderdonau.spacetrader.GameState.*;
import de.anderdonau.spacetrader.DataTypes.*;

public class VoyageTest {
    static GameState game(int seed) {
        GameState.setDifficulty(NORMAL);
        GameState g = new GameState(null, "Test", new Random(seed));
        g.DeterminePrices(g.here());
        return g;
    }

    GameState roundTrip(SaveGame_v120 save) throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try (ObjectOutputStream out=new ObjectOutputStream(bytes)) { out.writeObject(save); }
        try (ObjectInputStream in=new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return new GameState((SaveGame_v120)in.readObject());
        }
    }

    @Test public void galaxies() {
        int available=0, gemulon=0, daled=0, markets=0, ruins=0, bodies=0;
        for (int seed=42000;seed<42200;seed++) {
            GameState g=game(seed);
            Routes route=new Routes();
            Set<String> names=new HashSet<>();
            for (int i=0;i<MAXSOLARSYSTEM;i++) {
                assertTrue(names.add(g.getSystemLabel(i)));
                g.Mercenary[0].curSystem=i;
                SolarSystem s=g.SolarSystem[i];
                for (StellarBody b:s.bodies) {
                    bodies++;
                    if (b.hasMarket) markets++;
                    if (b.hasRuins) ruins++;
                }
                if (s.special==ALIENINVASION || s.special==EXPERIMENT) {
                    route.from(g,i,17);
                    if (s.special==ALIENINVASION) {
                        gemulon++;
                        assertTrue(route.jumps(GEMULONSYSTEM)<=6);
                        assertEquals(GEMULONRESCUED,g.SolarSystem[GEMULONSYSTEM].special);
                    } else {
                        daled++;
                        assertTrue(route.jumps(DALEDSYSTEM)<=10);
                        assertEquals(EXPERIMENTSTOPPED,g.SolarSystem[DALEDSYSTEM].special);
                    }
                }
                Missions jobs=g.voyage.jobs;
                jobs.leave();
                Missions.Offer o=jobs.offer(g);
                if (o==null) continue;
                available++;
                assertSame(o,jobs.offer(g));
                assertTrue(o.jumps>=1 && o.jumps<=2 && o.days>=o.jumps);
                assertTrue(g.SolarSystem[o.dest].special<0);
                assertEquals(o.jumps,g.voyage.routes(g).jumps(o.dest));
                jobs.accept(g,o);
                assertSame(o,jobs.active);
                if (o.freight()) Market.unload(g,o.good,o.count);
                g.clearGuildContract();
            }
        }
        System.out.println("96,000 boards, offers "+available+" timed starts "+gemulon+" / "+daled+
                " markets "+markets+" ruins "+ruins+" bodies "+bodies);
        assertTrue(available>93000);
        assertEquals(200,gemulon);
        assertEquals(200,daled);
    }

    @Test public void loadouts() {
        GameState g=game(723);
        int[] weapons=new int[Weapons.mWeapons.length];
        for (int i=0;i<=10000;i++) {
            g.GenerateOpponent(i==10000?FAMOUSCAPTAIN:PIRATE);
            Ship s=g.Opponent;
            assertTrue(g.FilledSlots(s.weapon)<=s.getType().weaponSlots);
            assertTrue(g.FilledSlots(s.gadget)<=s.getType().gadgetSlots);
            assertTrue(g.FilledSlots(s.shield)<=s.getType().shieldSlots);
            for (int w:s.weapon) if (w>=0 && i<10000) weapons[w]++;
            for (int sh:s.shield) assertNotEquals(5,sh);
        }
        System.out.println("10k pirate weapons "+Arrays.toString(weapons));
        assertEquals(0,weapons[QUANTUMLANCEWEAPON]);
        assertTrue(weapons[1]>0 && weapons[2]>0);
    }

    @Test public void timeAndFlight() throws Exception {
        GameState g=game(4);
        for (int i=0;i<9600;i++) {
            g.voyage.depart(g);
            int n=0;
            for (int click=20;click>=0;click--) {
                if (g.voyage.rollAt(click)) n++;
                assertFalse(g.voyage.rollAt(click));
            }
            assertEquals(1,n);
        }
        g.voyage.depart(g);
        g.GenerateOpponent(PIRATE);
        g.Clicks=15;
        g.currentState=Main.FRAGMENTS.ENCOUNTER;
        g.AutoAttack=true;
        g.voyage.combat.jamEnemy=true;
        GameState r=roundTrip(new SaveGame_v121(g));
        assertEquals(g.voyage.incidentClick,r.voyage.incidentClick);
        assertEquals(15,r.Clicks);
        assertFalse(r.AutoAttack);
        assertTrue(r.voyage.combat.jamEnemy);
        assertEquals(g.Mercenary[MAXCREWMEMBER].pilot,r.Mercenary[MAXCREWMEMBER].pilot);
        assertArrayEquals(g.Opponent.weapon,r.Opponent.weapon);
    }

    @Test public void cargoAndLegacy() throws Exception {
        GameState g=game(5);
        g.Credits=80000;
        g.customizeShip(0); g.customizeShip(1); g.customizeShip(2);
        assertEquals(5,g.Ship.TotalCargoBays());
        Market.load(g,ORE,3,755);
        assertEquals(252,Market.unload(g,ORE,1));
        assertEquals(503,Market.unload(g,ORE,2));
        assertEquals(0,g.BuyingPrice[ORE]);
        SaveGame_v120 old=new SaveGame_v120(g);
        old.Ship.weapon=Arrays.copyOf(old.Ship.weapon,3);
        GameState copy=roundTrip(old);
        assertEquals(5,copy.Ship.TotalCargoBays());
        assertEquals(MAXWEAPON,copy.Ship.weapon.length);
        assertEquals(-1,copy.Ship.weapon[4]);
        assertEquals(g.Credits,copy.Credits);
        assertNotNull(copy.voyage);
    }

    @Test public void jobs() throws Exception {
        for (int guild=0;guild<MAXGUILD;guild++) for (boolean first:new boolean[]{true,false}) {
            GameState g=game(17);
            g.SolarSystem[g.here()].controllingGuild=guild;
            Missions jobs=g.voyage.jobs;
            Missions.Offer o=jobs.offer(g);
            if (o.freight()) {
                Market.load(g,WATER,Market.free(g),0);
                jobs.accept(g,o);
                assertNull(jobs.active);
                Market.unload(g,WATER,g.Ship.cargo[WATER]);
            }
            jobs.accept(g,o);
            g=roundTrip(new SaveGame_v121(g));
            jobs=g.voyage.jobs;
            g.Mercenary[0].curSystem=o.dest;
            g.Days=g.ActiveContractDeadline;
            jobs.arrive(g);
            jobs.arrival(g);
            if (o.type==CONTRACT_BOUNTY) {
                g.Opponent.type=9;
                assertEquals("",jobs.progress(g,CONTRACT_BOUNTY));
                g.WarpSystem=g.voyage.localHunt=g.here();
                g.GenerateOpponent(PIRATE);
                jobs.progress(g,CONTRACT_BOUNTY);
            }
            if (o.type==CONTRACT_SURVEY) g.voyage.explore(g,g.SolarSystem[o.dest].bodies[o.orbit-1],false);
            assertTrue(jobs.ready);
            assertFalse(jobs.resolve(g,first).isEmpty());
            int credits=g.Credits;
            assertEquals("",jobs.resolve(g,first));
            assertEquals(credits,g.Credits);
            assertEquals(CONTRACT_NONE,g.ActiveContractType);
            assertEquals(guild==GUILD_SCIENTISTS && first,jobs.aegis);
            assertEquals(guild==GUILD_MERCENARIES && !first,jobs.quantum);
        }
    }

    @Test public void brokerAndDiscovery() {
        for (int seed=0;seed<200;seed++) {
            GameState g=game(seed);
            g.Credits=50000;
            Market m=g.voyage.market;
            Market.Quote q=m.quote(g,false);
            assertSame(q,m.quote(g,false));
            if (q.buying) {
                assertTrue(g.BuyPrice[q.good]==0 || q.price<=g.BuyPrice[q.good]);
                Market.load(g,q.good,q.remaining,123);
            } else assertTrue(q.price>=g.SellPrice[q.good]);
            assertFalse(m.exchange(g,q,q.remaining).isEmpty());
            assertEquals(0,m.limit(g,q));
            assertEquals("",m.exchange(g,q,1));
            while (!g.voyage.scan(g).isEmpty()) { }
            int data=g.SurveyData;
            assertEquals("",g.voyage.scan(g));
            assertEquals(data,g.SurveyData);
            StellarBody b=g.SolarSystem[g.here()].bodies[0];
            g.voyage.explore(g,b,true);
            int cr=g.Credits;
            assertEquals("",g.voyage.explore(g,b,true));
            assertEquals(cr,g.Credits);
        }
    }

    @Test public void waterAndNews() throws Exception {
        for (boolean deliver:new boolean[]{true,false}) {
            GameState g=game(21);
            int target=-1;
            for (int i=0;i<MAXSOLARSYSTEM && target<0;i++) {
                g.Mercenary[0].curSystem=i;
                g.DeterminePrices(i);
                g.SolarSystem[i].qty[MACHINERY]=4;
                g.voyage.jobs.leave();
                target=g.voyage.jobs.water(g);
            }
            assertTrue(target>=0);
            Missions j=g.voyage.jobs;
            int special=g.SolarSystem[g.here()].special;
            j.signWater(g);
            assertEquals(special,g.SolarSystem[g.here()].special);
            assertEquals(DROUGHT,g.SolarSystem[target].status);
            assertEquals(0,g.Ship.cargo[MACHINERY]);
            Market.load(g,MACHINERY,1,740);
            g=roundTrip(new SaveGame_v121(g));
            j=g.voyage.jobs;
            g.Mercenary[0].curSystem=target;
            g.DeterminePrices(target);
            int price=g.SellPrice[ORE], cash=g.Credits;
            g.Days=j.pumpDue;
            g.voyage.tick(g);
            assertEquals(target,j.pump);
            if (deliver) assertFalse(j.finishWater(g,true).isEmpty());
            else { g.Days++; g.voyage.tick(g); }
            assertEquals("",j.finishWater(g,true));
            assertEquals(deliver?cash+j.pumpPay:cash,g.Credits);
            assertEquals(deliver?0:1,g.Ship.cargo[MACHINERY]);
            assertEquals(price,g.SellPrice[ORE]);
            assertEquals(UNEVENTFUL,g.SolarSystem[target].status);
            assertTrue(j.pumpDone);
        }
    }

    @Test public void inspectPhysicalCargo() throws Exception {
        GameState g=game(42);
        g.SolarSystem[g.here()].controllingGuild=GUILD_PIRATES;
        Missions j=g.voyage.jobs;
        Missions.Offer o=j.offer(g);
        g.SmugglerHoldLevel=5;
        j.accept(g,o);
        assertTrue(o.count>0);
        assertEquals(o.count,g.Ship.cargo[o.good]);
        boolean seen=g.voyage.detected(g);
        assertEquals(seen,roundTrip(new SaveGame_v121(g)).voyage.detected(g));
        Market.load(g,o.good,5,500);
        assertTrue(g.voyage.detected(g));
        Market.unload(g,o.good,g.Ship.cargo[o.good]);
        int cash=g.Credits;
        g.Mercenary[0].curSystem=o.dest;
        assertTrue(j.arrival(g).contains("missing"));
        assertEquals(cash,g.Credits);
        assertEquals(0,g.BuyingPrice[o.good]);
    }

    @Test public void oldVersionsAndPendingWork() throws Exception {
        GameState g=game(44);
        SaveGame_v110 a=new SaveGame_v110(g);
        SaveGame_v111 b=new SaveGame_v111(g);
        a.SolarSystem=Arrays.copyOf(a.SolarSystem,120);
        b.SolarSystem=Arrays.copyOf(b.SolarSystem,120);
        for (GameState copy:new GameState[]{new GameState(a),new GameState(b)}) {
            assertEquals(g.Credits,copy.Credits);
            assertNotNull(copy.SolarSystem[479].bodies);
            assertEquals(MAXWEAPON,copy.Ship.weapon.length);
        }
        g.PendingLocalActionType=LOCAL_ACTION_EXPLORE;
        g.PendingLocalActionBody=0;
        g.PendingLocalActionSystem=g.here();
        g.PendingLocalActionTicks=3;
        g.currentState=Main.FRAGMENTS.LOCAL_TRAVEL;
        GameState restored=roundTrip(new SaveGame_v120(g));
        assertTrue(restored.hasPendingLocalAction());
        assertFalse(restored.voyage.explore(restored,restored.SolarSystem[restored.here()].bodies[0],false).isEmpty());
        restored.clearPendingLocalAction();
        assertFalse(roundTrip(new SaveGame_v121(restored)).hasPendingLocalAction());
    }

    @Test public void shipyard() throws Exception {
        GameState g=game(63);
        g.Credits=1000000;
        g.SolarSystem[g.here()].techLevel=7;
        assertTrue(g.BASEWEAPONPRICE(PARTICLEBEAMWEAPON)>0);
        assertEquals(0,g.BASEWEAPONPRICE(QUANTUMLANCEWEAPON));
        for (int i:new int[]{6,8,10}) assertTrue(g.BASEGADGETPRICE(i)>0);
        g.voyage.jobs.quantum=true;
        g.voyage.jobs.claim(g,true);
        assertTrue(g.voyage.jobs.quantum);
        g.customizeShip(0);
        g.voyage.jobs.claim(g,true);
        assertFalse(g.voyage.jobs.quantum);
        assertEquals(QUANTUMLANCEWEAPON,g.Ship.weapon[1]);
        Company c=g.voyage.company;
        int cash=g.Credits, price=g.BASESHIPPRICE(2);
        c.replace(g,2);
        assertEquals(cash-price,g.Credits);
        assertEquals(1,c.type);
        assertEquals(QUANTUMLANCEWEAPON,c.weapons[1]);
        assertEquals(-1,g.Ship.weapon[1]);
        assertEquals(2,g.Ship.type);
        assertEquals(0,g.CustomWeaponSlots);
        assertEquals(c.value(),roundTrip(new SaveGame_v121(g)).voyage.company.value());
    }

    @Test public void depotAndHaul() throws Exception {
        GameState g=game(29);
        g.Credits=100000;
        Company c=g.voyage.company;
        StellarBody b=g.SolarSystem[g.here()].bodies[0];
        b.type=StellarBody.ASTEROID_BELT;
        c.lease(g,b);
        assertEquals(g.here(),c.depot);
        g.Mercenary[2].curSystem=g.here();
        c.used(g);
        c.hire(g,2);
        int cash=g.Credits;
        Market.load(g,ORE,10,3165);
        c.transfer(g,true,10);
        assertEquals(3165,c.basis);
        c.transfer(g,false,3);
        assertEquals(3165,c.basis+g.BuyingPrice[ORE]);
        c.transfer(g,true,3);
        int dest=(g.here()+1)%MAXSOLARSYSTEM;
        g.SolarSystem[dest].techLevel=5;
        assertNull(c.plan(g,dest,true));
        g.SolarSystem[dest].visited=true;
        Company.Route r=c.plan(g,dest,true);
        assertNotNull(r);
        c.send(g,r,true);
        assertEquals(0,c.ore);
        assertEquals(10,c.freight);
        assertEquals(3165,c.cargoCost);
        g=roundTrip(new SaveGame_v121(g));
        c=g.voyage.company;
        c.shortage=true;
        c.risk=0;
        g.Days=c.due;
        c.day(g);
        c.day(g);
        assertEquals(cash-r.cost+r.qty*r.unitPrice,g.Credits);
        assertEquals(0,c.cargoCost);
        assertEquals(0,c.freight);
        assertEquals(Company.DOCK,c.order);
        c.shortage=false;
        c.ore=Company.STORAGE;
        cash=g.Credits;
        c.day(g);
        assertEquals(cash,g.Credits);
        assertEquals(Company.STORAGE,c.ore);
    }

    @Test public void equipmentAndTravel() {
        GameState g=game(9);
        for (int level:new int[]{BEGINNER,NORMAL,IMPOSSIBLE}) {
            GameState.setDifficulty(level);
            g.Credits=500000;
            for (int n=0;n<1200;n++) {
                g.GenerateOpponent(n%3==0?POLICE:n%3==1?PIRATE:TRADER);
                Ship s=g.Opponent;
                assertTrue(s.FilledCargoBays()<=s.TotalCargoBays());
                assertTrue(g.FilledSlots(s.weapon)<=s.getType().weaponSlots);
                assertTrue(g.FilledSlots(s.gadget)<=s.getType().gadgetSlots);
                for (int w:s.weapon) assertTrue(w<QUANTUMLANCEWEAPON);
            }
        }
        GameState.setDifficulty(NORMAL);
        g.Opponent.type=SCARABTYPE;
        Combat c=g.voyage.combat;
        g.Ship.weapon[0]=EMPBLASTERWEAPON;
        c.beginRound();
        assertEquals(0,c.roll(g,g.Ship,g.Opponent,false));
        assertFalse(c.jamEnemy);
        g.Opponent.type=1;
        for (int i=0;i<10;i++) c.roll(g,g.Ship,g.Opponent,false);
        assertTrue(c.jamEnemy);
        c.reset();
        assertFalse(c.jamEnemy);
        g.Ship.weapon[0]=RAILGUNWEAPON;
        g.Opponent.shield[0]=0;
        g.Opponent.shieldStrength[0]=100;
        for (int i=0;i<10 && c.pierce==0;i++) c.roll(g,g.Ship,g.Opponent,false);
        assertTrue(c.pierce>0);
        g.WildStatus=2;
        g.Mercenary[MAXCREWMEMBER-1].curSystem=g.here();
        assertTrue(g.canHire(MAXCREWMEMBER-1));
        assertEquals(0,g.MercenaryPriceHire(MAXCREWMEMBER-1));
        g.Ship.crew[1]=MAXCREWMEMBER-1;
        assertEquals(1,g.getPlayerTravelFleetSize());
        assertFalse(g.canHire(MAXCREWMEMBER-1));
    }

    @Test public void openingPricesAndDeadlines() throws Exception {
        GameState g=game(81);
        int here=g.here();
        g.Mercenary[0].trader=1;
        g.rand.setSeed(75);
        g.DeterminePrices(here);
        int lowSkill=g.BuyPrice[WATER];
        g.Mercenary[0].trader=10;
        g.rand.setSeed(75);
        g.DeterminePrices(here);
        assertTrue(g.BuyPrice[WATER]<lowSkill);
        assertEquals(1000,g.Credits);
        g.InvasionStatus=7;
        g.ExperimentStatus=11;
        assertEquals(" · due day 0",g.voyage.due(g,GEMULONSYSTEM));
        assertEquals(" · due day 0",g.voyage.due(g,DALEDSYSTEM));
        assertTrue(g.voyage.warning(g,1).contains("Gemulon"));
        assertTrue(g.voyage.warning(g,1).contains("experiment"));
        Missions jobs=g.voyage.jobs;
        Missions.Offer offer=jobs.offer(g);
        String text=offer.terms(g);
        g=roundTrip(new SaveGame_v121(g));
        jobs=g.voyage.jobs;
        assertEquals(text,jobs.offer(g).terms(g));
        jobs.declined=true;
        assertNull(jobs.offer(g));
        assertEquals(CONTRACT_NONE,g.ActiveContractType);
    }

    @Test public void approachAndDirectedRoute() {
        GameState g=game(100);
        g.SolarSystem[g.here()].controllingGuild=GUILD_MERCENARIES;
        Missions jobs=g.voyage.jobs;
        Missions.Offer o=jobs.offer(g);
        jobs.accept(g,o);
        g.WarpSystem=o.dest;
        g.voyage.depart(g);
        g.Opponent.type=o.hull;
        jobs.progress(g,CONTRACT_BOUNTY);
        assertTrue(jobs.ready);
        assertEquals("",jobs.progress(g,CONTRACT_BOUNTY));
        assertEquals("",jobs.resolve(g,true));
        g.Mercenary[0].curSystem=o.dest;
        g.voyage.arrive(g);
        assertFalse(jobs.resolve(g,true).isEmpty());
        assertEquals("",jobs.resolve(g,true));
        Routes r=new Routes();
        r.from(g,g.Wormhole[0],1);
        assertEquals(1,r.jumps(g.Wormhole[1]));
        r.from(g,g.Wormhole[1],1);
        assertTrue(r.jumps(g.Wormhole[0])>1);
    }

    @Test public void rescue() throws Exception {
        for (int option=0;option<3;option++) {
            GameState g=game(82);
            g.Credits=100000;
            Company c=g.voyage.company;
            g.Mercenary[1].curSystem=g.here();
            assertFalse(g.canHire(MAXCREWMEMBER-1));
            c.used(g); c.hire(g,1);
            assertFalse(g.canHire(1));
            c.order=Company.ESCORT;
            assertEquals(2,g.getPlayerTravelFleetSize());
            c.disable(g,2);
            assertEquals(1,g.getPlayerTravelFleetSize());
            assertTrue(c.deadline>=g.Days+g.voyage.routes(g).jumps(2));
            g=roundTrip(new SaveGame_v121(g));
            c=g.voyage.company;
            g.Days=c.deadline; c.day(g);
            assertTrue(c.disabled());
            if (option==0) { g.Mercenary[0].curSystem=2; c.rescue(g,false); }
            if (option==1) c.rescue(g,true);
            g.Days++; c.day(g);
            assertEquals(option<2,c.owned());
            assertEquals(option==2,c.lost[1]);
        }
    }
}
