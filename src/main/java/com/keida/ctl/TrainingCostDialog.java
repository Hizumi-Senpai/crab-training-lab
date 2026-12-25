package com.keida.ctl;

import javax.swing.*;
import javax.swing.event.DocumentListener;
import javax.swing.event.DocumentEvent;
import java.awt.Component;
import java.util.Locale;

/** Snapshot of the selected kit. Liquidation and edited supply counts are user
 * assumptions; carried prayer doses are observed where available, never a trade instruction or inferred bank quantity. */
final class TrainingCostDialog {
    private TrainingCostDialog(){}
    private static String gp(double value){return Double.isFinite(value)?String.format(Locale.US,"%,.0f GP",value):"Unknown";}
    private static String time(double value){return Double.isNaN(value)?"Unknown":Double.isInfinite(value)?"No limit in this model":String.format(Locale.US,"%.2f hr",value);}
    static void open(Component parent,long xpLeft,double xp,double upkeep,long capital,int points,int drain,int bonus,boolean restoreBoost,double ticks,double uptime,long observedPrayerDoses,ResourceLedger ledger,EquipmentSnapshot snapshot,LevelProjection.Projection projection){
        var panel=new JPanel();panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        panel.add(new JLabel("<html><b>Selected kit · flat-rate scenario</b><br>Equipment outlay: "+(capital==Long.MAX_VALUE?"Unknown":gp(capital))+"<br>Modeled replacement upkeep: "+gp(upkeep)+"/hr<br>Not a purchase order or cash-on-hand guarantee.</html>"));
        if(projection!=null){
            String detail=projection.complete?"Time: "+time(projection.hours)+"<br>Replacement consumption: "+gp(projection.consumption):
                "Unavailable at level "+projection.blockedLevel+" (check XP, eligibility and rate).";
            panel.add(new JLabel("<html><br><b>With level-ups · same kit</b><br>"+detail+
                "<br>Only selected skill increases; fixed stance, prayers and boosts.<br>Cashflow and stock calculations below use current rates.</html>"));
        }
        var doses=new JSpinner(new SpinnerNumberModel(Math.min(100_000_000L,observedPrayerDoses),-1L,100_000_000L,1L));
        var attacks=new JSpinner(new SpinnerNumberModel(-1L,-1L,100_000_000L,100L));
        panel.add(new JLabel("<html>Prayer potion doses (-1 unknown)<br>"+(observedPrayerDoses>=0?"Prefilled from carried unnoted potions; editable.":"Enter a known supply amount.")+"</html>"));panel.add(doses);
        var prepaid=new JSpinner(new SpinnerNumberModel(0L,0L,100_000_000_000L,1000L));
        panel.add(new JLabel("<html>Already-paid supplies / starter-charge credit (GP)<br>Optional; enter only value used during this plan.</html>"));panel.add(prepaid);
        panel.add(new JLabel("Attacks/casts supported by remaining supplies (-1 unknown)"));panel.add(attacks);
        panel.add(new JLabel("<html>Expected sale prices after training, one item per line.<br>Use ! after a price only for a confirmed tax-exempt item.<br>Leave blank to assume no liquidation.</html>"));
        var sales=new JTextArea(4,22);panel.add(new JScrollPane(sales));
        var resourceInputs=new java.util.LinkedHashMap<String,JSpinner>();
        var resourceSummary=new JLabel();
        if(!ledger.lines().isEmpty()){
            panel.add(new JSeparator());panel.add(new JLabel("<html><b>Expected resource usage</b><br>Visible inventory/equipped stacks prefilled; -1 unknown.<br>Pouch, secondary quiver and scanned bank shown separately.<br>Loaded charges require manual entry; horizons are estimates.</html>"));
            for(var line:ledger.lines()){
                long observed=line.physical?snapshot.carriedCount(line.itemId):-1;
                var input=new JSpinner(new SpinnerNumberModel(Math.min(100_000_000L,observed),-1L,100_000_000L,1L));
                panel.add(new JLabel(line.label+" · "+String.format(Locale.US,"%,.2f/hr",line.rate)));panel.add(input);
                resourceInputs.put(line.key,input);
                if(line.physical){
                    long pouch=snapshot.observations.pouchCount(line.itemId),quiver=snapshot.observations.quiverCount(line.itemId),bank=snapshot.observations.bankCount(line.itemId);
                    String bankAge=snapshot.observations.bankTime>0?java.time.format.DateTimeFormatter.ofPattern("MMM d HH:mm",Locale.US).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(snapshot.observations.bankTime)):"";
                    String extra=(pouch>0?"Pouch: "+pouch+" · ":"")+(quiver>0?"Secondary quiver container: "+quiver+" · ":"")+
                        (bank>=0?"Bank scan "+bankAge+": "+bank:"Bank quantity unknown");
                    panel.add(new JLabel("<html>"+extra+"<br>Not included in editable stock automatically.</html>"));
                }
            }
            panel.add(resourceSummary);
        }
        var result=new JLabel();panel.add(result);
        Runnable refresh=()->{
            try{
                var entered=TrainingCashflow.parseSales(sales.getText());
                long sale=0,fees=0;for(var s:entered){sale=Math.addExact(sale,s.price);fees=Math.addExact(fees,TrainingCashflow.geFee(s.price,s.exempt));}
                long count=((Number)doses.getValue()).longValue(),hits=((Number)attacks.getValue()).longValue();
                double prayerHours=drain==0?Double.POSITIVE_INFINITY:PrayerSupply.hoursFromFullDoses(points,drain,bonus,restoreBoost,count);
                double fuelHours=TrainingCashflow.attackHours(hits,ticks,uptime);
                double first=TrainingCashflow.firstKnownLimit(prayerHours,fuelHours);
                String text="<html>Gross assumed resale: "+gp(sale)+"<br>GE fees: "+gp(fees)+"<br>Net assumed resale: "+gp(sale-fees);
                if(xpLeft>=0&&capital!=Long.MAX_VALUE){
                    var flow=TrainingCashflow.project(xpLeft,xp,upkeep,capital,entered,((Number)prepaid.getValue()).longValue());
                    text+="<br>Time to goal: "+time(flow.hours)+"<br>Replacement consumption: "+gp(flow.consumption)+
                        "<br>Capital + replacement consumption: "+gp(flow.grossCash)+"<br>Net before credit, after sales: "+gp(flow.netCash)+
                        "<br>Future cash estimate before sales: "+gp(flow.remainingCash)+
                        "<br>Future cash after credit & sales: "+gp(flow.remainingNetCash);
                }else text+="<br>Target XP or equipment price unavailable.";
                text+="<br><br>Prayer supply duration: "+time(prayerHours)+"<br>Attack supply duration: "+time(fuelHours)+
                    "<br>First modeled supply limit: "+time(first);
                if(Double.isFinite(first)&&Double.isFinite(xp))text+="<br>XP before that modeled limit: "+String.format(Locale.US,"%,.0f",first*xp);
                text+="<br><br>Assumes full starting Prayer, continuous selected prayer,<br>no wasted doses, fixed XP rate and entered supply counts.<br>Other interruption sources, automatic starter-charge credits,<br>future prices and unmodeled costs excluded.</html>";
                result.setText(text);
                StringBuilder supply=new StringBuilder("<html>");
                double duration=xpLeft>=0&&Double.isFinite(xp)&&xp>0?xpLeft/xp:Double.NaN;
                for(var line:ledger.lines()){
                    long balance=((Number)resourceInputs.get(line.key).getValue()).longValue();
                    supply.append(line.label).append(line.physical?" (replacement stock): ":" (loaded): ").append(time(ledger.hours(line,balance)));
                    double needed=ledger.required(line,duration);
                    if(Double.isFinite(needed))supply.append(" · goal ").append(String.format(Locale.US,"%,.0f",needed));
                    supply.append("<br>");
                }
                for(String caveat:ledger.caveats())supply.append(caveat).append("<br>");
                resourceSummary.setText(supply.append("</html>").toString());
            }catch(IllegalArgumentException|ArithmeticException e){result.setText("<html>Invalid sale price input. Enter one whole GP value per line.</html>");}
        };
        doses.addChangeListener(e->refresh.run());prepaid.addChangeListener(e->refresh.run());attacks.addChangeListener(e->refresh.run());
        sales.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){refresh.run();}
            public void removeUpdate(DocumentEvent e){refresh.run();}
            public void changedUpdate(DocumentEvent e){refresh.run();}
        });
        resourceInputs.values().forEach(input->input.addChangeListener(e->refresh.run()));
        refresh.run();
        var scroll=new JScrollPane(panel);scroll.setPreferredSize(new java.awt.Dimension(420,580));
        SessionDialogs.message(parent,scroll,"Training costs & supplies",JOptionPane.PLAIN_MESSAGE);
    }
}
