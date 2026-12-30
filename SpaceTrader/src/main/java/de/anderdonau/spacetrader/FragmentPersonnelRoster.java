// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

public class FragmentPersonnelRoster extends PortPage {
    static final String[] DUTIES={"Repair · in-flight repairs","Scanner · avoid contact","Targeting · hit chance","Comms · better offers"};
    @Override void draw() {
        heading("Crew · "+g.MercenaryMoney()+" cr. per jump");
        for (int i=0;i<MAXCREW;i++) {
            final int slot=i;
            int id=g.Ship.crew[i];
            if (id<0) continue;
            line(i==0?person(0)+" · Commander":candidate(id));
            if (i>0) {
                android.widget.Button fire=button("Fire "+person(id),()->{});
                fire.setId(slot==1?R.id.btnFireCrew1:R.id.btnFireCrew2);
                fire.setOnClickListener(main::btnPersonnelRosterFireCallback);
            }
        }
        heading("Crew duties");
        for (int i=0;i<DUTIES.length;i++) {
            final int duty=i;
            button(DUTIES[i]+"\n"+person(g.getTravelDutyCrew(i)),()->{ g.cycleTravelDuty(duty); done(""); });
        }
        heading("For hire");
        if (g.GetForHire()<0) line("No pilots looking for work here.");
        for (int i=1;i<MAXCREWMEMBER;i++) if (g.canHire(i)) {
            line(candidate(i));
            android.widget.Button hire=button("Hire "+person(i),()->{});
            hire.setTag(i);
            hire.setOnClickListener(main::btnPersonnelRosterHireCallback);
        }
        button("Fleet",()->go(Main.FRAGMENTS.FLEET_MANAGEMENT));
    }
}
