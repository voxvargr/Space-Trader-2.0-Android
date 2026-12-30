/*
 * Copyright (c) 2014 Benjamin Schieder
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 */

package de.anderdonau.spacetrader.DataTypes;

import de.anderdonau.spacetrader.GameState;

public class Weapons {
	public static Weapon[] mWeapons = {
		new Weapon("Pulse laser", GameState.PULSELASERPOWER, 2000, 5, 34,
			"Cheap, reliable starter laser. Good for small pirate craft."),
		new Weapon("Beam laser", GameState.BEAMLASERPOWER, 12500, 6, 25,
			"Mid-range laser with more power than a pulse laser."),
		new Weapon("Military laser", GameState.MILITARYLASERPOWER, 35000, 7, 16,
			"Classic high-output military armament."),
		new Weapon("Ion cannon", GameState.IONCANNONPOWER, 52000, 6, 12,
			"Half again as strong against shields, half power against bare hull."),
		new Weapon("Railgun", GameState.RAILGUNPOWER, 64000, 6, 10,
			"One quarter of rail damage bypasses shields."),
		new Weapon("Plasma lance", GameState.PLASMALANCEPOWER, 90000, 7, 8,
			"A third more power against bare hull."),
		new Weapon("EMP blaster", GameState.EMPBLASTERPOWER, 76000, 7, 8,
			"A hit halves the next volley."),
		new Weapon("Missile rack", GameState.MISSILERACKPOWER, 115000, 7, 6,
			"Double power on the opening shot and every third round after that. Half power while reloading."),
		new Weapon("Particle beam", GameState.PARTICLEBEAMPOWER, 155000, 7, 4,
			"Advanced beam weapon that performs well against shields and hull alike."),
		new Weapon("Quantum lance", GameState.QUANTUMLANCEPOWER, 240000, 8, 2,
			"Prototype. Ask the bounty hunters about the last warrant."),
		// The weapons below cannot be bought through normal equipment shops.
		new Weapon("Morgan's laser", GameState.MORGANLASERPOWER, 50000, 8, 0,
			"A unique weapon with illegal modifications and a frightening burn profile.")
	};

	public static class Weapon {
		public String name;
		public int    power;
		public int    price;
		public int    techLevel;
		public int    chance; // Chance that this is fitted in a slot
		public String description;

		public Weapon(String name, int power, int price, int techLevel, int chance) {
			this(name, power, price, techLevel, chance, "");
		}

		public Weapon(String name, int power, int price, int techLevel, int chance, String description) {
			this.name = name;
			this.power = power;
			this.price = price;
			this.techLevel = techLevel;
			this.chance = chance;
			this.description = description;
		}
	}
}
