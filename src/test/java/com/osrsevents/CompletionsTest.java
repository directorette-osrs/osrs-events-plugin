package com.osrsevents;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

public class CompletionsTest
{
	private final Set<Quest> quests = new HashSet<>();
	private final Set<Integer> varbits = new HashSet<>();
	private final Completions.Source source = new Completions.Source()
	{
		@Override
		public boolean questDone(Quest quest)
		{
			return quests.contains(quest);
		}

		@Override
		public boolean diaryDone(int varbit)
		{
			return varbits.contains(varbit);
		}
	};
	private final Completions completions = new Completions();

	private List<Completions.Found> ticks(int count)
	{
		List<Completions.Found> last = null;
		for (int i = 0; i < count; i++)
		{
			List<Completions.Found> found = completions.tick("Alt", source);
			if (!found.isEmpty())
			{
				last = found;
			}
		}
		return last == null ? completions.tick("Alt", source) : last;
	}

	private void settle()
	{
		for (int i = 0; i < Completions.SETTLE_TICKS; i++)
		{
			completions.tick("Alt", source);
		}
	}

	@Test
	public void whatWasDoneBeforeLoginIsNotReported()
	{
		quests.add(Quest.COOKS_ASSISTANT);
		varbits.add(VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE);
		settle();
		assertTrue(ticks(Completions.SCAN_TICKS).isEmpty());
	}

	@Test
	public void reportsAQuestFinishedAfterLogin()
	{
		settle();
		quests.add(Quest.COOKS_ASSISTANT);
		List<Completions.Found> found = ticks(Completions.SCAN_TICKS);
		assertEquals(1, found.size());
		assertEquals("quest", found.get(0).kind);
		assertEquals(Quest.COOKS_ASSISTANT.getName(), found.get(0).name);
		assertTrue(ticks(Completions.SCAN_TICKS).isEmpty());
	}

	@Test
	public void reportsADiaryTierFinishedAfterLogin()
	{
		settle();
		varbits.add(VarbitID.ATJUN_MED_DONE);
		List<Completions.Found> found = ticks(Completions.SCAN_TICKS);
		assertEquals(1, found.size());
		assertEquals("diary", found.get(0).kind);
		assertEquals("Karamja Diary (Medium)", found.get(0).name);
	}

	@Test
	public void aRelogKeepsWhatWasSeen()
	{
		settle();
		completions.loggedOut();
		quests.add(Quest.COOKS_ASSISTANT);
		assertEquals(1, ticks(Completions.SCAN_TICKS).size());
	}

	@Test
	public void anotherCharacterStartsFresh()
	{
		settle();
		quests.add(Quest.COOKS_ASSISTANT);
		completions.loggedOut();
		for (int i = 0; i < Completions.SETTLE_TICKS; i++)
		{
			completions.tick("Main", source);
		}
		assertTrue(completions.tick("Main", source).isEmpty());
	}

	@Test
	public void aDiaryVarbitChangeLooksAtOnce()
	{
		settle();
		varbits.add(VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE);
		assertTrue(Completions.isDiaryVarbit(VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE));
		completions.nudge();
		assertEquals(1, completions.tick("Alt", source).size());
	}
}
