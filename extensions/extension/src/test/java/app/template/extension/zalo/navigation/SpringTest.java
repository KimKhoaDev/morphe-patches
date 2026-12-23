package app.template.extension.zalo.navigation;

import static org.junit.Assert.assertTrue;

import app.template.extension.zalo.navigation.liquidglass.Spring;
import org.junit.Test;

public class SpringTest {
    @Test
    public void overshootsThenSettles() {
        Spring spring = new Spring(300f, 0.5f);
        float peak = 0f;
        for (int frame = 0; frame < 240; frame++) {
            spring.step(1f, 1f / 60f);
            peak = Math.max(peak, spring.value);
        }
        assertTrue(peak > 1.1f);
        assertTrue(spring.settled(1f));
    }
}
