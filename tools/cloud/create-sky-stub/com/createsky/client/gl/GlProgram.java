package com.createsky.client.gl;

/**
 * The one class of Create: Sky our code names ({@code mixin/CreateSkyShaderMixin}), so the mod compiles on Claude's cloud
 * machines, which can't reach cursemaven.com (see build.gradle). Compiled against only: it is never in our jar or a run.
 */
public class GlProgram {
    /** Set in the constructor, never {@code = 0}: javac would copy that constant into our own class. */
    public final int id;

    public GlProgram(int id) {
        this.id = id;
    }
}
