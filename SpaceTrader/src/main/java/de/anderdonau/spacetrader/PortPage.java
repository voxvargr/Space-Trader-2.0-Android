// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.graphics.Typeface;

/** Shared controls for the short, scrollable port forms. */
abstract class PortPage extends MyFragment {
    GameState g;
    Voyage v;
    Missions jobs;
    Company fleet;
    SolarSystem port;
    private LinearLayout column;
    private ScrollView scroll;

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle saved) {
        gameState = g = (GameState)getArguments().getSerializable("gamestate");
        v = g.voyage;
        jobs = v.jobs;
        fleet = v.company;
        scroll = new ScrollView(main);
        column = new LinearLayout(main);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(12),dp(6),dp(12),dp(20));
        scroll.addView(column);
        update();
        return scroll;
    }

    int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }

    @Override public boolean update() {
        if (column==null || !isAdded()) return false;
        column.removeAllViews();
        port = g.SolarSystem[g.here()];
        line(g.getSystemLabel(g.here())+"  ·  Day "+g.Days+"  ·  "+g.Credits+" cr.  ·  "+Market.free(g)+" free bays");
        if (fleet.disabled()) line("Mayday at "+g.getSystemLabel(fleet.location)+". Rescue by day "+fleet.deadline+".");
        draw();
        return true;
    }

    abstract void draw();
    void top() { update(); scroll.scrollTo(0,0); }
    TextView line(String s) {
        TextView t = new TextView(main);
        t.setTextSize(16);
        t.setPadding(dp(4),dp(4),dp(4),dp(4));
        t.setText(s);
        column.addView(t);
        return t;
    }
    void heading(String s) {
        TextView t=line(s);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(19);
        t.setPadding(dp(4),dp(12),dp(4),dp(2));
    }
    Button button(String s, Runnable action) {
        Button b = new Button(main);
        b.setText(s);
        b.setAllCaps(false);
        b.setSingleLine(false);
        b.setMinHeight(dp(48));
        b.setOnClickListener(view -> { if (isAdded() && g.currentState != Main.FRAGMENTS.ENCOUNTER) action.run(); });
        column.addView(b, -1, -2);
        return b;
    }
    void confirm(String title, String msg, String yes, Runnable action) {
        new AlertDialog.Builder(main).setTitle(title).setMessage(msg).setNegativeButton("Cancel",null)
            .setPositiveButton(yes,(dialog,which)->{ if (isAdded()) action.run(); }).show();
    }
    void done(String text) {
        main.saveGame();
        update();
        if (!text.isEmpty()) new AlertDialog.Builder(main).setMessage(text).setPositiveButton("OK",null).show();
    }
    void go(Main.FRAGMENTS target) { main.changeFragment(target); }
    void chart(int dest) {
        if (dest<0 || dest>=MAXSOLARSYSTEM || dest==g.here()) return;
        Routes r=v.routes(g);
        int jumps=r.jumps(dest), next=r.next(dest);
        String name=g.getSystemLabel(dest);
        if (next<0) { line("Out of range. A longer-range ship is needed."); return; }
        button("Chart "+name+" · "+jumps+" jump"+(jumps==1?"":"s"),()->{
            Runnable track=()->{
                g.TrackedSystem=dest;
                g.WarpSystem=next;
                main.WarpSystem=g.SolarSystem[next];
                go(Main.FRAGMENTS.SHORT_RANGE_CHART);
            };
            if (g.TrackedSystem>=0 && g.TrackedSystem!=dest)
                confirm("Change course?", "Replace "+g.getSystemLabel(g.TrackedSystem)+" with "+name+"?", "Track",track);
            else track.run();
        });
    }

    interface Quantity { void choose(int n); }
    void quantity(String title,int max,Quantity action) {
        if (max<1) return;
        NumberPicker p=new NumberPicker(main);
        p.setMinValue(1); p.setMaxValue(max); p.setValue(max); p.setWrapSelectorWheel(false);
        new AlertDialog.Builder(main).setTitle(title).setView(p).setNegativeButton("Cancel",null)
            .setPositiveButton("Continue",(d,i)->{ p.clearFocus(); if (isAdded()) action.choose(p.getValue()); }).show();
    }

    String person(int id) {
        return id<0 ? "Off" : id==0 ? g.NameCommander : main.MercenaryName[g.Mercenary[id].nameIndex];
    }
    String candidate(int id) {
        CrewMember c=g.Mercenary[id];
        return person(id)+" · "+g.MercenaryPriceHire(id)+" cr./day\nPilot "+c.pilot+"  Fighter "+c.fighter+
                "  Trader "+c.trader+"  Engineer "+c.engineer;
    }
}
