package com.keida.ctl;

import java.awt.*;
import java.util.Locale;
import javax.swing.*;

/** Small display rules shared by every combat skill. */
final class RateLayout {
    private RateLayout(){}
    static JPanel centeredGrid(JPanel grid){
        JPanel panel=new JPanel(new GridBagLayout());
        panel.setName("Centered equipment");
        grid.setPreferredSize(new Dimension(180,202));
        panel.add(grid);
        Ui.height(panel,202);
        return panel;
    }
    static void setupHeading(JLabel label,String text){
        label.setHorizontalAlignment(SwingConstants.CENTER);
        Ui.height(label,Short.MAX_VALUE);
        label.setText("<html><div style='text-align:center'>"+text+"</div></html>");
    }
    static String hours(int xp,int target,double rate){
        if(xp<0)return "—";
        long left=TrainingMath.remaining(xp,target);
        if(left==0)return "0.0";
        if(!Double.isFinite(rate)||rate<=0)return "—";
        return hours(left/rate);
    }
    static String hours(double hours){
        return hours>9999?">9,999":String.format(Locale.US,"%.1f",hours);
    }
    static Color actualColor(double actual,double estimated){
        if(!Double.isFinite(actual)||!Double.isFinite(estimated)||estimated<=0||Math.round(actual)==Math.round(estimated))return EquipmentGrid.UNKNOWN;
        return actual>estimated?EquipmentGrid.OWNED:EquipmentGrid.LOCKED;
    }
}
