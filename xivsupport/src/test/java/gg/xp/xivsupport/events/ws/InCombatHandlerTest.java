package gg.xp.xivsupport.events.ws;

import gg.xp.reevent.events.EventDistributor;
import gg.xp.reevent.events.EventMaster;
import gg.xp.reevent.events.InitEvent;
import gg.xp.reevent.events.TestEventCollector;
import gg.xp.xivsupport.events.state.InCombatChangeEvent;
import gg.xp.xivsupport.events.state.XivState;
import gg.xp.xivsupport.sys.XivMain;
import org.picocontainer.MutablePicoContainer;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.List;

public class InCombatHandlerTest {

	private EventMaster master;
	private XivState state;
	private TestEventCollector tec;

	@BeforeMethod
	public void setUp() {
		MutablePicoContainer pico = XivMain.testingMasterInit();
		master = pico.getComponent(EventMaster.class);
		EventDistributor dist = pico.getComponent(EventDistributor.class);
		dist.acceptEvent(new InitEvent());
		state = pico.getComponent(XivState.class);
		tec = new TestEventCollector();
		dist.registerHandler(InCombatChangeEvent.class, tec);
	}

	private List<Boolean> send(boolean act, boolean game) {
		tec.clear();
		master.pushEventAndWait(new ActWsRawMsg("{\"type\":\"InCombat\",\"inACTCombat\":%s,\"inGameCombat\":%s}".formatted(act, game)));
		return tec.getEventsOf(InCombatChangeEvent.class).stream().map(InCombatChangeEvent::isInCombat).toList();
	}

	@Test
	public void actOnlyCombatEndsWhenActEnds() {
		// Someone else's fight nearby: ACT sees combat, the player never enters it
		Assert.assertEquals(send(true, false), List.of(true));
		Assert.assertEquals(send(false, false), List.of(false));
		Assert.assertFalse(state.inCombat());

		// The next real pull must start combat again
		Assert.assertEquals(send(true, false), List.of(true));
		Assert.assertEquals(send(true, true), List.of());
		Assert.assertTrue(state.inCombat());
	}

	@Test
	public void actEndingMidFightDoesNotEndCombat() {
		Assert.assertEquals(send(true, false), List.of(true));
		Assert.assertEquals(send(true, true), List.of());
		// ACT timing out (e.g. a long downtime) must not end combat while the game is still in combat
		Assert.assertEquals(send(false, true), List.of());
		Assert.assertTrue(state.inCombat());
		Assert.assertEquals(send(false, false), List.of(false));
		Assert.assertFalse(state.inCombat());
	}

	@Test
	public void gameEndingCombatEndsItWhileActIsStillInCombat() {
		Assert.assertEquals(send(true, true), List.of(true));
		Assert.assertEquals(send(true, false), List.of(false));
		Assert.assertFalse(state.inCombat());
	}
}
