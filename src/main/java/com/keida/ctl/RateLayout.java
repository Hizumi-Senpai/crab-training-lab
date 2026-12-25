package com.keida.ctl;

import java.awt.*;
import java.util.Locale;
import javax.swing.*;

/** Shared compact two-column comparison for every combat skill. */
final class RateLayout {
    static final Color GOLD=new Color(0xe2b85e);
    private RateLayout(){}
    static JPanel create(JLabel estimated,JLabel actual,JLabel estimateTime,JLabel actualTime,JLabel stance,JLabel liveState){
        JPanel row=new JPanel(new GridLayout(1,2,0,0));
        row.setName("XP comparison columns");
        JPanel left=column(estimated,estimateTime,stance);
        JPanel right=column(actual,actualTime,liveState);
        left.setBorder(BorderFactory.createEmptyBorder(0,0,0,4));
        right.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,1,0,0,new Color(0x505050)),BorderFactory.createEmptyBorder(0,6,0,0)));
        row.add(left);row.add(right);
        int h=estimated.getFontMetrics(estimated.getFont()).getHeight();
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE,h*4+8));
        row.setBorder(BorderFactory.createEmptyBorder(3,0,3,0));
        return row;
    }
    private static JPanel column(JLabel rate,JLabel time,JLabel detail){
        JPanel p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        int h=rate.getFontMetrics(rate.getFont()).getHeight();
        for(JLabel label:new JLabel[]{rate,time,detail}){
            label.setAlignmentX(Component.LEFT_ALIGNMENT);
            label.setVerticalAlignment(SwingConstants.TOP);
            int height=label==rate?h*2+2:h+1;
            label.setMinimumSize(new Dimension(0,height));
            label.setPreferredSize(new Dimension(0,height));
            label.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
            p.add(label);
        }
        return p;
    }
    static JPanel centeredGrid(JPanel grid){
        JPanel panel=new JPanel(new GridBagLayout());
        panel.setName("Centered equipment");
        grid.setPreferredSize(new Dimension(180,202));
        panel.add(grid);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE,202));
        return panel;
    }
    static void setupHeading(JLabel label,String text){
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE,Short.MAX_VALUE));
        label.setText("<html><div style='text-align:center'>"+text+"</div></html>");
    }
    static String timeToGoal(int xp,int target,double rate){
        if(xp<0)return "— hrs to "+target;
        long left=TrainingMath.remaining(xp,target);
        if(left==0)return "0.0 hrs to "+target;
        if(!Double.isFinite(rate)||rate<=0)return "— hrs to "+target;
        double hours=left/rate;
        return (hours>9999?">9,999":String.format(Locale.US,"%.1f",hours))+" hrs to "+target;
    }
    static Color actualColor(double actual,double estimated){
        if(!Double.isFinite(actual)||!Double.isFinite(estimated)||estimated<=0||Math.round(actual)==Math.round(estimated))return EquipmentGrid.UNKNOWN;
        return actual>estimated?EquipmentGrid.OWNED:EquipmentGrid.LOCKED;
    }
    static void actual(JLabel rate,JLabel time,JLabel detail,double actual,double estimated,int liveXp,int target,String value,String tooltip){
        rate.setText("<html>Actual<br><b>"+value+"</b></html>");
        rate.setForeground(actualColor(actual,estimated));
        rate.setToolTipText(tooltip);
        time.setText(timeToGoal(liveXp,target,actual));
        time.setToolTipText("Remaining live skill XP divided by the recent actual XP/hr; changes as the rate and goal change.");
        detail.setText(Double.isFinite(actual)?"Live sample":" ");
    }
}
