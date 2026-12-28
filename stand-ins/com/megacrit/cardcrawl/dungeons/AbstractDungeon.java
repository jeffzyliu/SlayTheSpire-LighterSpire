package com.megacrit.cardcrawl.dungeons;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.vfx.AbstractGameEffect;
import java.util.ArrayList;

/** tests/DrawsTest.java runs this. The real one also draws its effects in loops, with other things between them. */
public class AbstractDungeon {
    public static ArrayList<AbstractGameEffect> effectList = new ArrayList<AbstractGameEffect>();
    public static AbstractCard other = new AbstractCard();

    public void render(SpriteBatch sb) {
        for (AbstractGameEffect effect : effectList) effect.render(sb);
        other.render(sb);
        for (AbstractGameEffect effect : effectList) effect.render(sb);
        sb.setColor(1, 1, 1, 1);
    }
}
