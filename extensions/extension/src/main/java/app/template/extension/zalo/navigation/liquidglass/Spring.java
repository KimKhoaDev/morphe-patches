package app.template.extension.zalo.navigation.liquidglass;

/** Damped harmonic oscillator with unit mass, integrated in small steps so it stays stable. */
public final class Spring {
    private final float stiffness;
    private final float damping;
    public float value;
    public float velocity;

    public Spring(float stiffness, float dampingRatio) {
        this.stiffness = stiffness;
        this.damping = 2f * dampingRatio * (float) Math.sqrt(stiffness);
    }

    public void step(float target, float seconds) {
        for (float left = seconds; left > 0f; left -= 0.004f) {
            float dt = Math.min(left, 0.004f);
            velocity += (stiffness * (target - value) - damping * velocity) * dt;
            value += velocity * dt;
        }
    }

    public boolean settled(float target) {
        return Math.abs(value - target) < 0.001f && Math.abs(velocity) < 0.01f;
    }
}
