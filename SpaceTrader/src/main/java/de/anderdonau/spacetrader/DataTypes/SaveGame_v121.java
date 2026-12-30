// Space Trader 2.3 · GPL-2.0-or-later
package de.anderdonau.spacetrader.DataTypes;

import de.anderdonau.spacetrader.GameState;
import de.anderdonau.spacetrader.Voyage;

/** Add a versioned extension without changing the legacy serialized class descriptors. */
public final class SaveGame_v121 extends SaveGame_v120 {
    private static final long serialVersionUID = 1L;
    public final Voyage voyage;
    public final int[] opponentSkills;
    public SaveGame_v121(GameState g) {
        super(g);
        voyage = g.voyage;
        CrewMember c = g.Mercenary[GameState.MAXCREWMEMBER];
        opponentSkills = new int[]{c.pilot, c.fighter, c.trader, c.engineer};
    }
}
