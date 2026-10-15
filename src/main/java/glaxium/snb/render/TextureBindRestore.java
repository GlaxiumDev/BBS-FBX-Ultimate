package glaxium.snb.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

public final class TextureBindRestore
{
    public static final class Snapshot
    {
        private final int activeUnit;
        private final int boundOnUnit0;

        private Snapshot(int activeUnit, int boundOnUnit0)
        {
            this.activeUnit = activeUnit;
            this.boundOnUnit0 = boundOnUnit0;
        }

        public int boundOnUnit0()
        {
            return this.boundOnUnit0;
        }
    }

    private TextureBindRestore()
    {
    }

    public static Snapshot capture()
    {
        int activeUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GL30.glActiveTexture(GL30.GL_TEXTURE0);
        int boundOnUnit0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL30.glActiveTexture(activeUnit);

        return new Snapshot(activeUnit, boundOnUnit0);
    }

    public static void restore(Snapshot snapshot)
    {
        if (snapshot == null)
        {
            return;
        }

        GL30.glActiveTexture(GL30.GL_TEXTURE0);
        GL30.glBindTexture(GL30.GL_TEXTURE_2D, snapshot.boundOnUnit0);
        GL30.glActiveTexture(snapshot.activeUnit);
    }
}
