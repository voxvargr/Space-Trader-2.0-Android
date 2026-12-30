// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

public class FragmentMissions extends PortPage {
    private boolean history;

    @Override void draw() {
        if (g.ActiveContractType!=CONTRACT_NONE) {
            int dest=g.ActiveContractDestination;
            heading(jobs.active==null?g.contractName():jobs.active.title());
            line(jobs.objective(g)+"\nDue day "+g.ActiveContractDeadline+" · "+g.ActiveContractReward+" cr.");
            if (jobs.active!=null && jobs.active.purchase>0 && g.Ship.cargo[jobs.active.good]<jobs.active.count)
                button("Buy Cargo",()->go(Main.FRAGMENTS.BUY_CARGO));
            chart(dest);
            if (dest==g.here() && jobs.ready && jobs.active!=null) {
                int guild=jobs.active.guild;
                line(Missions.CHOICE[guild]);
                button(Missions.FIRST[guild],()->done(jobs.resolve(g,true)));
                button(Missions.SECOND[guild],()->done(jobs.resolve(g,false)));
            } else if (dest==g.here()) button("Local System",()->go(Main.FRAGMENTS.LOCAL_SYSTEM));
            button("Abandon job",()->confirm("Withdraw?", "You lose three points of standing.", "Withdraw",
                    ()->done(g.failGuildContract("Withdrawn."))));
        }
        if (jobs.pump>=0) {
            heading("The Water Board");
            line("One crate of Machines to "+g.getSystemLabel(jobs.pump)+" by day "+jobs.pumpDue+" · "+jobs.pumpPay+" cr.");
            chart(jobs.pump);
            if (g.here()==jobs.pump && g.Ship.cargo[MACHINERY]>0)
                button("Deliver pump",()->confirm("End drought?", "Water prices will change. Sell carried Water first if you wish.",
                        "Deliver",()->done(jobs.finishWater(g,true))));
            else if (g.BuyPrice[MACHINERY]>0) button("Buy Cargo",()->go(Main.FRAGMENTS.BUY_CARGO));
        }
        if (fleet.disabled()) {
            chart(fleet.location);
            button("Rescue or tow",()->go(Main.FRAGMENTS.FLEET_MANAGEMENT));
        }
        String classic=main.getOpenQuestsText().trim();
        if (!classic.equals("There are no open quests.")) {
            heading("Open quests");
            line(classic);
            if (g.InvasionStatus>0 && g.InvasionStatus<8) chart(GEMULONSYSTEM);
            if (g.ExperimentStatus>0 && g.ExperimentStatus<12) chart(DALEDSYSTEM);
            if (g.ReactorStatus>0 && g.ReactorStatus<21) chart(NIXSYSTEM);
            if (g.MoonBought) chart(UTOPIASYSTEM);
        }
        Missions.Offer o=jobs.offer(g);
        if (o!=null) {
            heading("Guild offer");
            line(o.terms(g));
            if (o.freight() && Market.free(g)+(o.purchase>0?g.Ship.cargo[o.good]:0)<o.count) line("Make room for the shipment first.");
            else button("Accept job",()->done(jobs.accept(g,o)));
            chart(o.dest);
            button("Decline",()->{ jobs.declined=true; done(""); });
        } else if (g.ActiveContractType==CONTRACT_NONE) line("No more offers here this visit.");
        int target=jobs.water(g);
        if (target>=0) {
            heading("The Water Board");
            line(g.getSystemLabel(target)+" needs one crate of Machines in three days. Buy it yourself.\n"
                    +g.BuyPrice[MACHINERY]+" cr. here · pays "+jobs.pumpBid+" cr. · one bay");
            button("Accept Water Board job",()->{ jobs.signWater(g); done("Buy Machines before leaving."); });
            chart(target);
            button("Decline pump job",()->{ jobs.waterOffer=-1; done(""); });
        }
        if (jobs.quantum || jobs.aegis) button("Collect prototype",()->go(Main.FRAGMENTS.SHIP_CUSTOMIZATION));
        if (!v.log.isEmpty()) {
            button(history?"Hide log":"Captain's log",()->{history=!history;update();});
            if (history) line(v.log);
        }
        main.saveGame();
    }
}
