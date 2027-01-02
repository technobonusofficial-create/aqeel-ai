package com.cybertitanium.myra;

import org.junit.Test;
import java.util.Arrays;
import static org.junit.Assert.*;

public class VoiceTurnLoopTest {
    @Test public void halfDuplexVoiceTurnStateHasFourStrictStatesAnd550MsCooldown() {
        assertEquals(550L, LiveClient.ECHO_COOLDOWN_MS);
        assertEquals(
                Arrays.asList(
                        LiveClient.VoiceTurnState.IDLE,
                        LiveClient.VoiceTurnState.LISTENING,
                        LiveClient.VoiceTurnState.THINKING,
                        LiveClient.VoiceTurnState.SPEAKING),
                Arrays.asList(LiveClient.VoiceTurnState.values()));
    }
}
