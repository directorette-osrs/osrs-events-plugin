package com.osrsevents;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;

/**
 * Finds quests and achievement diary tiers that were completed while playing.
 *
 * Neither announces itself in one reliable message, so the game's own state is
 * read instead: a quest's state and a diary tier's varbit, both of which are 1
 * or FINISHED once done. The first look after a login only records what is
 * already done, so an old account does not report its whole history.
 */
final class Completions
{
	/** A game tick is 0.6s; six seconds is prompt enough for something done once. */
	static final int SCAN_TICKS = 10;
	/** Varbits are not all loaded on the first tick after a login. */
	static final int SETTLE_TICKS = 10;

	enum Diary
	{
		ARDOUGNE("Ardougne", VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE, VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE,
			VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE, VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE),
		DESERT("Desert", VarbitID.DESERT_DIARY_EASY_COMPLETE, VarbitID.DESERT_DIARY_MEDIUM_COMPLETE,
			VarbitID.DESERT_DIARY_HARD_COMPLETE, VarbitID.DESERT_DIARY_ELITE_COMPLETE),
		FALADOR("Falador", VarbitID.FALADOR_DIARY_EASY_COMPLETE, VarbitID.FALADOR_DIARY_MEDIUM_COMPLETE,
			VarbitID.FALADOR_DIARY_HARD_COMPLETE, VarbitID.FALADOR_DIARY_ELITE_COMPLETE),
		FREMENNIK("Fremennik", VarbitID.FREMENNIK_DIARY_EASY_COMPLETE, VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE,
			VarbitID.FREMENNIK_DIARY_HARD_COMPLETE, VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE),
		KANDARIN("Kandarin", VarbitID.KANDARIN_DIARY_EASY_COMPLETE, VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE,
			VarbitID.KANDARIN_DIARY_HARD_COMPLETE, VarbitID.KANDARIN_DIARY_ELITE_COMPLETE),
		KARAMJA("Karamja", VarbitID.ATJUN_EASY_DONE, VarbitID.ATJUN_MED_DONE,
			VarbitID.ATJUN_HARD_DONE, VarbitID.KARAMJA_DIARY_ELITE_COMPLETE),
		KOUREND("Kourend & Kebos", VarbitID.KOUREND_DIARY_EASY_COMPLETE, VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE,
			VarbitID.KOUREND_DIARY_HARD_COMPLETE, VarbitID.KOUREND_DIARY_ELITE_COMPLETE),
		LUMBRIDGE("Lumbridge & Draynor", VarbitID.LUMBRIDGE_DIARY_EASY_COMPLETE, VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE,
			VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE, VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE),
		MORYTANIA("Morytania", VarbitID.MORYTANIA_DIARY_EASY_COMPLETE, VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE,
			VarbitID.MORYTANIA_DIARY_HARD_COMPLETE, VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE),
		VARROCK("Varrock", VarbitID.VARROCK_DIARY_EASY_COMPLETE, VarbitID.VARROCK_DIARY_MEDIUM_COMPLETE,
			VarbitID.VARROCK_DIARY_HARD_COMPLETE, VarbitID.VARROCK_DIARY_ELITE_COMPLETE),
		WESTERN("Western Provinces", VarbitID.WESTERN_DIARY_EASY_COMPLETE, VarbitID.WESTERN_DIARY_MEDIUM_COMPLETE,
			VarbitID.WESTERN_DIARY_HARD_COMPLETE, VarbitID.WESTERN_DIARY_ELITE_COMPLETE),
		WILDERNESS("Wilderness", VarbitID.WILDERNESS_DIARY_EASY_COMPLETE, VarbitID.WILDERNESS_DIARY_MEDIUM_COMPLETE,
			VarbitID.WILDERNESS_DIARY_HARD_COMPLETE, VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE);

		static final String[] TIERS = {"Easy", "Medium", "Hard", "Elite"};

		final String area;
		final int[] varbits;

		Diary(String area, int... varbits)
		{
			this.area = area;
			this.varbits = varbits;
		}

		/** "Ardougne Diary (Easy)". */
		String tier(int index)
		{
			return area + " Diary (" + TIERS[index] + ")";
		}
	}

	/** What the game says right now; the plugin answers from the client. */
	interface Source
	{
		boolean questDone(Quest quest);

		boolean diaryDone(int varbit);
	}

	static final class Found
	{
		final String kind;
		final String name;

		Found(String kind, String name)
		{
			this.kind = kind;
			this.name = name;
		}
	}

	private final Set<String> done = new HashSet<>();
	private int ticks;
	private boolean seeded;

	/** The next login may be another character. */
	void reset()
	{
		done.clear();
		ticks = 0;
		seeded = false;
	}

	/** Call once per game tick while logged in; returns what was newly completed. */
	List<Found> tick(Source source)
	{
		ticks++;
		if (ticks < (seeded ? SCAN_TICKS : SETTLE_TICKS))
		{
			return new ArrayList<>();
		}
		ticks = 0;

		List<Found> found = new ArrayList<>();
		for (Quest quest : Quest.values())
		{
			if (source.questDone(quest) && done.add("quest:" + quest.getName()))
			{
				found.add(new Found("quest", quest.getName()));
			}
		}
		for (Diary diary : Diary.values())
		{
			for (int tier = 0; tier < diary.varbits.length; tier++)
			{
				if (source.diaryDone(diary.varbits[tier]) && done.add("diary:" + diary.tier(tier)))
				{
					found.add(new Found("diary", diary.tier(tier)));
				}
			}
		}

		if (!seeded)
		{
			seeded = true;
			return new ArrayList<>();
		}
		return found;
	}
}
