// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader;

import de.anderdonau.spacetrader.DataTypes.*;
import static de.anderdonau.spacetrader.GameState.*;

/** Finish a pending flight from a pre-2.3 save exactly once. */
public class FragmentLocalTravel extends PortPage {
    @Override void draw() {
        line("Arriving at the work site.");
        main.getWindow().getDecorView().post(()->{
            if (isAdded() && g.currentState==Main.FRAGMENTS.LOCAL_TRAVEL) main.finishLocalActionTravel();
        });
    }
}
