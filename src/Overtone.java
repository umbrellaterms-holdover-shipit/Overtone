import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class Overtone extends JPanel {
    static final Color BG=new Color(0x080B17), PANEL=new Color(0x12182A), INK=new Color(0xDAE3F7), MUTED=new Color(0x8997B4), EDGE=new Color(0x303954), ACTIVE=new Color(0x9464E8);
    final AudioSources sources=new AudioSources();
    final JPanel workspace=new JPanel(new BorderLayout());
    final List<ProcessorPane> panes=new ArrayList<>();
    final Timer timer=new Timer(33,e->tick());
    ProcessorPane active;
    JComponent root;
    int nextId=1;
    enum Side { LEFT, RIGHT, ABOVE, BELOW }
    Overtone(){
        super(new BorderLayout());setBackground(BG);workspace.setBackground(BG);
        JPanel toolbar=new JPanel(new BorderLayout());toolbar.setBackground(PANEL);toolbar.setBorder(BorderFactory.createEmptyBorder(10,15,10,15));
        JLabel title=new JLabel("∿  Overtone");title.setFont(new Font("Segoe UI",Font.PLAIN,24));title.setForeground(INK);toolbar.add(title,BorderLayout.WEST);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));actions.setOpaque(false);
        JButton add=button("+ Processor"), right=button("Split right"), down=button("Split down");
        add.addActionListener(e->{JPopupMenu menu=new JPopupMenu();item(menu,"Amplitude graph",()->addProcessor(Side.RIGHT));item(menu,"Amplitude graph below",()->addProcessor(Side.BELOW));menu.show(add,0,add.getHeight());});
        right.addActionListener(e->addProcessor(Side.RIGHT));down.addActionListener(e->addProcessor(Side.BELOW));
        actions.add(add);actions.add(right);actions.add(down);toolbar.add(actions,BorderLayout.EAST);add(toolbar,BorderLayout.NORTH);add(workspace,BorderLayout.CENTER);
        addProcessor(Side.RIGHT);timer.start();
    }
    static JButton button(String text){JButton b=new JButton(text);b.setForeground(INK);b.setBackground(PANEL);b.setFocusPainted(false);b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(EDGE),BorderFactory.createEmptyBorder(6,10,6,10)));return b;}
    static void item(JPopupMenu menu,String text,Runnable action){JMenuItem i=new JMenuItem(text);i.addActionListener(e->action.run());menu.add(i);}
    void tick(){sources.refresh();for(ProcessorPane p:panes)p.refresh();}
    void select(ProcessorPane p){if(active==p)return;if(active!=null)active.highlight(false);active=p;if(p!=null)p.highlight(true);}
    ProcessorPane addProcessor(Side side){ProcessorPane p=new ProcessorPane(nextId++);panes.add(p);if(root==null)setRoot(p);else dock(p,active!=null?active:panes.get(0),side);select(p);return p;}
    void setRoot(JComponent node){workspace.removeAll();root=node;if(node!=null)workspace.add(node,BorderLayout.CENTER);else{JLabel empty=new JLabel("Add a processor to begin",SwingConstants.CENTER);empty.setForeground(MUTED);workspace.add(empty,BorderLayout.CENTER);}workspace.revalidate();workspace.repaint();}
    void install(Container parent,boolean first,JComponent node){if(parent instanceof JSplitPane s){if(first)s.setLeftComponent(node);else s.setRightComponent(node);}else setRoot(node);}
    void dock(ProcessorPane p,ProcessorPane target,Side side){
        if(p==target)return;
        Container parent=target.getParent();boolean first=parent instanceof JSplitPane s&&s.getLeftComponent()==target;
        boolean horizontal=side==Side.LEFT||side==Side.RIGHT, before=side==Side.LEFT||side==Side.ABOVE;
        JSplitPane split=new JSplitPane(horizontal?JSplitPane.HORIZONTAL_SPLIT:JSplitPane.VERTICAL_SPLIT);split.setBorder(null);split.setBackground(BG);split.setDividerSize(7);split.setContinuousLayout(true);split.setResizeWeight(.5);split.setMinimumSize(new Dimension(0,0));
        if(split.getUI() instanceof BasicSplitPaneUI ui)ui.getDivider().setBackground(EDGE);
        install(parent,first,split);split.setLeftComponent(before?p:target);split.setRightComponent(before?target:p);
        SwingUtilities.invokeLater(()->{if(split.getParent()!=null)split.setDividerLocation(.5);});workspace.revalidate();workspace.repaint();
    }
    void detach(ProcessorPane p){Container parent=p.getParent();if(parent instanceof JSplitPane s){JComponent sibling=(JComponent)(s.getLeftComponent()==p?s.getRightComponent():s.getLeftComponent());Container grand=s.getParent();boolean first=grand instanceof JSplitPane g&&g.getLeftComponent()==s;int divider=grand instanceof JSplitPane g?g.getDividerLocation():0;s.remove(p);s.remove(sibling);install(grand,first,sibling);if(grand instanceof JSplitPane g)g.setDividerLocation(divider);}else if(root==p)setRoot(null);workspace.revalidate();workspace.repaint();}
    void close(ProcessorPane p){detach(p);panes.remove(p);p.setSource(null);if(active==p)select(panes.isEmpty()?null:panes.get(0));}
    void move(ProcessorPane p,ProcessorPane target,Side side){if(p==target||!panes.contains(p)||!panes.contains(target))return;detach(p);dock(p,target,side);select(p);}
    void drop(ProcessorPane p,Point screen){for(ProcessorPane target:panes){if(target==p||!target.isShowing())continue;Point pt=new Point(screen);SwingUtilities.convertPointFromScreen(pt,target);if(!target.contains(pt))continue;double x=pt.x/(double)target.getWidth(),y=pt.y/(double)target.getHeight();double min=Math.min(Math.min(x,1-x),Math.min(y,1-y));Side side=min==x?Side.LEFT:min==1-x?Side.RIGHT:min==y?Side.ABOVE:Side.BELOW;move(p,target,side);break;}}
    void disposeWorkspace(){timer.stop();for(ProcessorPane p:new ArrayList<>(panes))p.setSource(null);sources.close();}
    final class ProcessorPane extends JPanel {
        final AmplitudeGraph graph=new AmplitudeGraph();final JButton sourceButton=button("Source");final JLabel heading;AudioSources.Source source;
        ProcessorPane(int id){super(new BorderLayout());setBackground(BG);setMinimumSize(new Dimension(100,85));
            JPanel bar=new JPanel(new BorderLayout(5,0));bar.setBackground(PANEL);bar.setBorder(BorderFactory.createEmptyBorder(4,7,4,5));
            heading=new JLabel("⠿  Amplitude "+id);heading.setForeground(INK);heading.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));heading.setToolTipText("Drag to another pane to dock; click to select");bar.add(heading,BorderLayout.WEST);
            JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,0));controls.setOpaque(false);JButton close=button("×");close.setToolTipText("Close processor");sourceButton.setToolTipText("Choose microphone or WAV");controls.add(sourceButton);controls.add(close);bar.add(controls,BorderLayout.CENTER);add(bar,BorderLayout.NORTH);add(graph,BorderLayout.CENTER);
            sourceButton.addActionListener(e->{select(this);sourceMenu();});close.addActionListener(e->close(this));
            MouseAdapter drag=new MouseAdapter(){Point start;public void mousePressed(MouseEvent e){select(ProcessorPane.this);start=e.getLocationOnScreen();}public void mouseReleased(MouseEvent e){if(start!=null&&start.distance(e.getLocationOnScreen())>12)drop(ProcessorPane.this,e.getLocationOnScreen());start=null;}};heading.addMouseListener(drag);bar.addMouseListener(drag);graph.addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent e){select(ProcessorPane.this);}});
            highlight(false);setSource(sources.defaultMic());
        }
        void highlight(boolean on){setBorder(BorderFactory.createLineBorder(on?ACTIVE:EDGE));}
        void setSource(AudioSources.Source next){if(source==next)return;if(source!=null)source.release();source=next;if(next!=null){next.retain();sourceButton.setText(shortName(next.name));sourceButton.setToolTipText(next.name);graph.source=next;}else graph.source=null;graph.repaint();}
        String shortName(String name){return name.length()>22?name.substring(0,19)+"…":name;}
        void refresh(){if(source!=null&&(source.live||graph.lastFrame!=source.frame||!graph.lastStatus.equals(source.status)))graph.repaint();}
        void sourceMenu(){JPopupMenu menu=new JPopupMenu();for(AudioSources.Source s:sources.available()){JRadioButtonMenuItem i=new JRadioButtonMenuItem(s.name,s==source);i.addActionListener(e->setSource(s));menu.add(i);}menu.addSeparator();item(menu,"Open WAV…",()->{JFileChooser chooser=new JFileChooser();chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("WAV audio","wav","wave"));if(chooser.showOpenDialog(this)==JFileChooser.APPROVE_OPTION){File f=chooser.getSelectedFile();setSource(sources.wav(f));}});item(menu,"Refresh microphones",()->{sources.discover();sourceMenu();});if(source!=null&&source.live)item(menu,"Reconnect selected microphone",()->source.restart());menu.show(sourceButton,0,sourceButton.getHeight());}
    }
    public static void main(String[] args){SwingUtilities.invokeLater(()->{JFrame f=new JFrame("Overtone");Overtone view=new Overtone();f.setContentPane(view);f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);f.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){view.disposeWorkspace();}});f.setMinimumSize(new Dimension(650,400));f.setSize(1280,780);f.setLocationRelativeTo(null);f.setVisible(true);});}
}
