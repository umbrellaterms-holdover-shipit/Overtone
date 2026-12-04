import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.util.Arrays;
import java.util.Locale;

public final class Overtone extends JPanel {
    static final int RATE = 48000, SECONDS = 10, CAPACITY = RATE * SECONDS;
    static final Color INK = new Color(0xDAE3F7), MUTED = new Color(0x8997B4);
    static final Color CYAN = new Color(0x36DFFF), VIOLET = new Color(0xA15AFF);
    final float[] ring = new float[CAPACITY], snapshot = new float[CAPACITY];
    int write, count;
    volatile float[] file;
    volatile float fileRate;
    volatile String status = "Starting microphone…";
    volatile boolean live = true;
    volatile TargetDataLine input;
    volatile int generation;
    final Timer timer = new Timer(33, e -> {if(live) repaint();});
    final JButton open = new JButton("Open WAV"), mic = new JButton("Live mic");

    Overtone() {
        setLayout(new BorderLayout()); setBackground(new Color(0x080B17));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false); header.setBorder(BorderFactory.createEmptyBorder(10,24,10,24));
        JLabel name = new JLabel("∿  Overtone"); name.setForeground(INK);
        name.setFont(new Font("Segoe UI", Font.PLAIN, 25)); header.add(name, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); actions.setOpaque(false);
        for (JButton b : new JButton[]{mic,open}) {
            b.setForeground(INK); b.setBackground(new Color(0x171D32)); b.setFocusPainted(false);
            b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x313A57)), BorderFactory.createEmptyBorder(8,15,8,15)));
            actions.add(b);
        }
        header.add(actions, BorderLayout.EAST); add(header, BorderLayout.NORTH);
        open.addActionListener(e -> choose()); mic.addActionListener(e -> startMic());
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK), "open");
        getActionMap().put("open", new AbstractAction(){public void actionPerformed(ActionEvent e){choose();}});
        timer.start();
    }
    synchronized void append(byte[] bytes, int n) {
        for (int i=0;i+1<n;i+=2) {
            ring[write]=(short)((bytes[i]&255)|(bytes[i+1]<<8))/32768f;
            write=(write+1)%CAPACITY; if(count<CAPACITY)count++;
        }
    }
    synchronized void copyLive() {
        int missing=CAPACITY-count; Arrays.fill(snapshot,0,missing,0f);
        int start=(write-count+CAPACITY)%CAPACITY, first=Math.min(count,CAPACITY-start);
        System.arraycopy(ring,start,snapshot,missing,first);
        System.arraycopy(ring,0,snapshot,missing+first,count-first);
    }
    void stopMic() { TargetDataLine old; synchronized(this){live=false; generation++; old=input; input=null;} if(old!=null)old.close(); }
    void startMic() {
        stopMic(); file=null; live=true; status="Starting microphone…";
        synchronized(this){write=0; count=0;}
        final int ticket=generation;
        new Thread(() -> {
            TargetDataLine line=null;
            try {
                AudioFormat format=new AudioFormat(RATE,16,1,true,false);
                line=AudioSystem.getTargetDataLine(format); line.open(format,4096);
                synchronized(this){if(ticket!=generation || !live)return;input=line;line.start();status="Live microphone · 48 kHz";}
                byte[] buffer=new byte[2048];
                while(live && ticket==generation){int n=line.read(buffer,0,buffer.length);synchronized(this){if(ticket==generation && n>0)append(buffer,n);}}
            } catch(Exception ex){synchronized(this){if(ticket==generation)status="Microphone unavailable · Open WAV to inspect audio";}}
            finally {if(line!=null)line.close();synchronized(this){if(input==line)input=null;}}
        },"microphone").start();
    }
    void choose() {
        JFileChooser chooser=new JFileChooser(); chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("WAV audio", "wav", "wave"));
        if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File selected=chooser.getSelectedFile(); stopMic(); file=null; final int ticket=generation; status="Loading "+selected.getName(); repaint();
        new SwingWorker<float[],Void>() {
            float rate;
            protected float[] doInBackground() throws Exception {
                try(AudioInputStream original=AudioSystem.getAudioInputStream(selected)) {
                    AudioFormat src=original.getFormat(); rate=src.getSampleRate(); int channels=src.getChannels();
                    if(!Float.isFinite(rate)||rate<=0||channels<1||channels>32)throw new IOException("Unsupported audio format");
                    AudioFormat pcm=new AudioFormat(rate,16,channels,true,false);
                    try(AudioInputStream in=AudioSystem.getAudioInputStream(pcm,original)) {
                        int frame=channels*2, max=30_000_000, size=0; float[] data=new float[65536]; byte[] b=new byte[frame*4096];
                        for(int n;(n=in.read(b))!=-1;) {
                            if(isCancelled() || ticket!=generation)throw new IOException("Cancelled");
                            for(int i=0;i+frame<=n;i+=frame) {
                                if(size==max)throw new IOException("File exceeds 30 million sample limit");
                                if(size==data.length)data=Arrays.copyOf(data,Math.min(max,data.length*2));
                                float sum=0; for(int c=0;c<channels;c++){int j=i+2*c;sum+=(short)((b[j]&255)|(b[j+1]<<8))/32768f;}
                                data[size++]=sum/channels;
                            }
                        }
                        if(size==0)throw new IOException("Empty audio file");return Arrays.copyOf(data,size);
                    }
                }
            }
            protected void done(){if(ticket!=generation)return;try{float[] data=get();fileRate=rate;file=data;status=selected.getName()+" · "+String.format(Locale.ROOT,"%.1f kHz",rate/1000);}
                catch(Exception ex){file=null;status="Could not open WAV";JOptionPane.showMessageDialog(Overtone.this,ex.getCause()==null?ex.toString():ex.getCause().getMessage(),"Audio load failed",JOptionPane.ERROR_MESSAGE);}repaint();}
        }.execute();
    }
    static float[] extrema(float[] a,int columns) {
        float[] p=new float[columns*2];
        for(int x=0;x<columns;x++) {
            int lo=(int)((long)x*a.length/columns), hi=(int)((long)(x+1)*a.length/columns);
            hi=Math.max(lo+1,hi); float min=1,max=-1;
            for(int i=lo;i<hi;i++){min=Math.min(min,a[i]);max=Math.max(max,a[i]);}
            p[2*x]=min;p[2*x+1]=max;
        }return p;
    }
    static String time(double t,boolean live){if(live)return t>=-0.0001?"Now":String.format(Locale.ROOT,"%.0f s",t);if(t<60)return String.format(Locale.ROOT,"%.1f s",t);return String.format(Locale.ROOT,"%d:%02d",(int)t/60,(int)t%60);}
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics); Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w=getWidth(),h=getHeight(),left=85,top=112,right=w-33,bottom=h-76;
        g.setPaint(new GradientPaint(0,0,new Color(0x080B16),w,h,new Color(0x111025)));g.fillRect(0,0,w,h);
        g.setColor(new Color(0x20263C));g.drawLine(0,60,w,60);
        g.setFont(new Font("Segoe UI",Font.PLAIN,13)); g.setColor(new Color(0x48DCC6));if(status.startsWith("Microphone unavailable")||status.startsWith("Could not"))g.setColor(new Color(0xE9AA67));g.fillOval(left,77,8,8);g.setColor(MUTED);g.drawString(status,left+18,85);
        if(right<=left||bottom<=top){g.dispose();return;}
        int pw=right-left,ph=bottom-top; double mid=(top+bottom)/2.0, half=ph/2.0;
        float[] a=file; boolean scrolling=live; if(a==null){if(scrolling){copyLive();a=snapshot;}else a=new float[]{0};}
        double duration=scrolling?SECONDS:(file==null?0:a.length/fileRate);
        for(int i=0;i<=10;i++){
            int y=top+ph*i/10;g.setColor(i==5?new Color(0x404C6A):new Color(0x1C2339));g.drawLine(left,y,right,y);
            String label=String.format(Locale.ROOT,"%.2f",1-i*.2);g.setColor(MUTED);g.drawString(label,left-12-g.getFontMetrics().stringWidth(label),y+4);
            int x=left+pw*i/10;g.setColor(new Color(0x1C2339));g.drawLine(x,top,x,bottom);
            if(i==0||i==10||pw>=700||i%2==0){String s=time(duration*i/10-(scrolling?duration:0),scrolling);g.setColor(MUTED);g.drawString(s,x-g.getFontMetrics().stringWidth(s)/2,bottom+24);}
        }
        g.setColor(new Color(0x4C5D7E));g.drawLine(left,top,left,bottom);g.drawLine(left,bottom,right,bottom);
        g.setColor(INK);g.drawString("Time",(left+right-g.getFontMetrics().stringWidth("Time"))/2,bottom+51);
        Graphics2D label=(Graphics2D)g.create();label.rotate(-Math.PI/2);label.drawString("Amplitude",-(top+bottom+label.getFontMetrics().stringWidth("Amplitude"))/2,23);label.dispose();
        int columns=Math.max(2,(int)Math.ceil(pw*g.getTransform().getScaleX()));
        Shape clip=g.getClip();g.clipRect(left,top,pw+1,ph+1);
        if(a.length>=columns){
            float[] p=extrema(a,columns);Path2D.Double outline=new Path2D.Double();
            for(int x=0;x<columns;x++){double xx=left+(double)x*pw/(columns-1), yy=mid-p[2*x+1]*half;if(x==0)outline.moveTo(xx,yy);else outline.lineTo(xx,yy);}
            for(int x=columns-1;x>=0;x--)outline.lineTo(left+(double)x*pw/(columns-1),mid-p[2*x]*half);outline.closePath();
            g.setPaint(new LinearGradientPaint(left,0,right,0,new float[]{0,.5f,1},new Color[]{CYAN,VIOLET,CYAN}));
            g.setComposite(AlphaComposite.SrcOver.derive(.09f));g.setStroke(new BasicStroke(9,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(outline);
            g.setComposite(AlphaComposite.SrcOver.derive(.19f));g.setStroke(new BasicStroke(3,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(outline);
            g.setComposite(AlphaComposite.SrcOver.derive(.78f));g.fill(outline);g.setComposite(AlphaComposite.SrcOver);g.setStroke(new BasicStroke(.7f));g.draw(outline);
        }else{
            Path2D.Double path=new Path2D.Double();for(int i=0;i<a.length;i++){double x=left+(double)i*pw/Math.max(1,a.length-1),y=mid-a[i]*half;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}if(a.length==1)path.lineTo(right,mid-a[0]*half);
            g.setColor(CYAN);g.setStroke(new BasicStroke(1.3f));g.draw(path);
        }
        g.setClip(clip);g.dispose();
    }
    public static void main(String[] args){SwingUtilities.invokeLater(()->{
        JFrame f=new JFrame("Overtone");Overtone view=new Overtone();f.setContentPane(view);f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        f.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){view.stopMic();view.timer.stop();}});
        f.setMinimumSize(new Dimension(640,400));f.setSize(1280,780);f.setLocationRelativeTo(null);f.setVisible(true);view.startMic();
    });}
}
