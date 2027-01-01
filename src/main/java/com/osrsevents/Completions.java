package com.osrsevents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;

/**
 * Finds quests and achievement diary tiers that were completed while playing.
 *
 * Neither announces itself in one reliable message, so the game's own state is
 * read instead: a quest's state and a diary tier's varbit, both of which are 1
 * or FINISHED once done. The first look at a character only records what is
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
		/** The game's own check (proc area_task_complete) wants 2 for the first three tiers and 1 for elite. */
		KARAMJA("Karamja", new int[]{2, 2, 2, 1}, VarbitID.ATJUN_EASY_DONE, VarbitID.ATJUN_MED_DONE,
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
		/** The value of each tier's varbit once it is done. */
		final int[] doneAt;

		Diary(String area, int... varbits)
		{
			this(area, new int[]{1, 1, 1, 1}, varbits);
		}

		Diary(String area, int[] doneAt, int... varbits)
		{
			this.area = area;
			this.varbits = varbits;
			this.doneAt = doneAt;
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

		int varbit(int varbit);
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

	/** What each character has already been seen to have done, so a relog in the same session loses nothing. */
	private final Map<String, Set<String>> seen = new HashMap<>();
	private int ticks;
	/** Only a known character looks early: a new one waits for the login to finish loading. */
	private boolean nudged;

	/** Varbits load in after a login, so the first look waits a moment. */
	void loggedOut()
	{
		ticks = 0;
	}

	/** Something that can mean a completion (a diary varbit changed): look at the next tick. */
	void nudge()
	{
		nudged = true;
	}

	void clear()
	{
		seen.clear();
		ticks = 0;
	}

	/** Call once per game tick while logged in; returns what was newly completed. */
	List<Found> tick(String character, Source source)
	{
		boolean known = seen.containsKey(character);
		ticks++;
		if (ticks < (known ? SCAN_TICKS : SETTLE_TICKS) && !(known && nudged))
		{
			return new ArrayList<>();
		}
		ticks = 0;
		nudged = false;

		Set<String> done = seen.computeIfAbsent(character, name -> new HashSet<>());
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
				if (source.varbit(diary.varbits[tier]) == diary.doneAt[tier] && done.add("diary:" + diary.tier(tier)))
				{
					found.add(new Found("diary", diary.tier(tier)));
				}
			}
		}

		// The first look at a character only records what was already done.
		return known ? found : new ArrayList<>();
	}

	/** Whether this varbit is one of the diary completion flags. */
	static boolean isDiaryVarbit(int varbit)
	{
		for (Diary diary : Diary.values())
		{
			for (int id : diary.varbits)
			{
				if (id == varbit)
				{
					return true;
				}
			}
		}
		return false;
	}
}
