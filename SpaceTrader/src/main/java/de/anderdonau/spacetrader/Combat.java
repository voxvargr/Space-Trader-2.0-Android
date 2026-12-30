// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import java.io.Serializable;

/** The ordinary pools exclude quest equipment. A bigger hull can support more costly weapons. */
final class Combat implements Serializable {
    private static final long serialVersionUID = 1L;
    static final int WEAPON = 0, SHIELD = 1, GADGET = 2;
    int round, pierce;
    boolean jamPlayer, jamEnemy;
    String effect = "";

    static int draw(GameState g, int kind, int faction) {
        int size = kind == WEAPON ? MAXWEAPONTYPE : kind == SHIELD ? MAXSHIELDTYPE : MAXGADGETTYPE;
        int[] weights = new int[size];
        int sum = 0;
        int tier = Math.min(4, Math.max(0,g.Opponent.type/3 + getDifficulty()-NORMAL)
                + Math.max(0,Math.min(2,g.CurrentWorth()/100000)));
        for (int i=0; i<size; i++) {
            int w;
            if (kind == WEAPON) {
                if (i == QUANTUMLANCEWEAPON || i > 2 + 2*tier) continue;
                w = Weapons.mWeapons[i].chance;
                if (faction == POLICE && (i == IONCANNONWEAPON || i == EMPBLASTERWEAPON)) w *= 2;
                if (faction == PIRATE && i == RAILGUNWEAPON) w *= 2;
                if (faction == TRADER && i == PULSELASERWEAPON) w *= 2;
            } else if (kind == SHIELD) {
                if (i == 5 || i > 2+tier) continue;
                w = Shields.mShields[i].chance;
            } else {
                if (g.Opponent.HasGadget(i) || Gadgets.mGadgets[i].price > 30000 + 40000*tier) continue;
                w = Gadgets.mGadgets[i].chance;
                if (i == EXTRABAYS && faction == TRADER) w *= 3;
            }
            sum += weights[i] = w;
        }
        if (sum == 0) return -1;
        int roll = g.GetRandom(sum);
        for (int i=0; i<size; i++) if ((roll -= weights[i]) < 0) return i;
        throw new IllegalStateException("Equipment weights");
    }

    void reset() {
        jamPlayer = jamEnemy = false;
        round = pierce = 0;
        effect = "";
    }

    void beginRound() { round++; effect = ""; }

    int roll(GameState g, Ship a, Ship d, boolean underAttack) {
        int power=0, rail=0, beam=0;
        boolean emp=false, shield=d.TotalShieldStrength()>0;
        pierce=0;
        for (int w : a.weapon) {
            if (w<0 || (d.type==SCARABTYPE && w!=PULSELASERWEAPON && w!=MORGANLASERWEAPON)) continue;
            int p=Weapons.mWeapons[w].power;
            switch (w) {
                case IONCANNONWEAPON: p=shield?p*3/2:p/2; break;
                case RAILGUNWEAPON: rail+=p; break;
                case PLASMALANCEWEAPON: if (!shield) p+=p/3; break;
                case EMPBLASTERWEAPON: emp=true; break;
                case MISSILERACKWEAPON: p=round%3==1?2*p:p/2; break;
                case PARTICLEBEAMWEAPON: beam+=p; break;
            }
            power+=p;
        }
        Company c=g.voyage.company;
        if (!underAttack && c.escort() && d.type!=SCARABTYPE) power+=Math.min(12,c.firepower()/3);
        if (power<=0) return 0;
        int floor=beam/3;
        int damage=floor+g.GetRandom(Math.max(1,power*(100+2*a.EngineerSkill())/100-2*floor));
        if (underAttack ? jamEnemy : jamPlayer) {
            damage/=2;
            if (underAttack) jamEnemy=false; else jamPlayer=false;
        }
        if (emp && damage>0) {
            if (underAttack) jamPlayer=true; else jamEnemy=true;
            effect+=underAttack?" Your next volley is weakened.":" Enemy volley weakened.";
        }
        if (underAttack && c.escort() && damage>1 && g.GetRandom(100)<20 && !(g.DebugEnabled && g.DebugGodHull)) {
            c.hull-=damage/2;
            damage-=damage/2;
            if (c.hull<=0) {
                c.disable(g,g.voyage.localHunt>=0?g.here():g.WarpSystem);
                g.EncounterPlayerFleetSize=1;
                effect+=" Escort disabled! Rescue due day "+c.deadline+".";
            } else effect+=" Escort took fire.";
        }
        if (shield) pierce=damage*rail/(4*power);
        return damage-pierce;
    }
}
