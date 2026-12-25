package com.keida.ctl;

import java.awt.*;
import javax.swing.*;

/** Small painted rays inside the slot, avoiding layout changes or extra input targets. */
final class UpgradeGlowButton extends JButton {
    UpgradeGlowButton(String text){super(text);}
    void glow(boolean enabled,int frame){
        putClientProperty("upgradeHint",enabled);putClientProperty("glowFrame",frame);repaint();
    }
    @Override protected void paintComponent(Graphics g){
        super.paintComponent(g);
        if(!Boolean.TRUE.equals(getClientProperty("upgradeHint")))return;
        int f=getClientProperty("glowFrame") instanceof Integer?(Integer)getClientProperty("glowFrame"):0;
        float brightness=f>=40?.65f:(float)(.45+.40*(.5+.5*Math.sin(f*Math.PI/6)));
        Graphics2D p=(Graphics2D)g.create();
        try{
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int w=getWidth(),h=getHeight();
            p.setColor(new Color(98,218,176,(int)(brightness*225)));
            p.setStroke(new BasicStroke(1.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            // Rays at corners, contained in existing slot bounds.
            for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
                int x=sx<0?5:w-6,y=sy<0?5:h-6;
                p.drawLine(x,y,x+sx*3,y+sy*3);
                p.drawLine(x-sx*3,y,x-sx*5,y+sy*2);
                p.drawLine(x,y-sy*3,x+sx*2,y-sy*5);
            }
            p.setColor(new Color(98,218,176,(int)(brightness*100)));
            p.drawRoundRect(2,2,Math.max(0,w-5),Math.max(0,h-5),5,5);
        }finally{p.dispose();}
    }
}
