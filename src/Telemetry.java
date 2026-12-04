import javax.swing.*;
import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Pitchbench port. Analysis is independent of UI and audio devices. */
final class Telemetry {
    static final int N=4096, RATE=Overtone.RATE;
    record Reading(float rms, float pitch, float confidence, float[] spectrum, float[] harmonics) {
        static Reading empty(){return new Reading(0,0,0,new float[N/2],new float[8]);}
    }
    record Point(float pitch,float rms,float pitchStd,float rmsStd){}
    static Reading analyze(float[] input){
        if(input.length!=N)throw new IllegalArgumentException("Expected "+N+" samples");
        double sum=0,mean=0;for(float x:input){mean+=x;sum+=x*x;}mean/=N;
        float rms=(float)Math.sqrt(sum/N);
        float[] centered=new float[N];for(int i=0;i<N;i++)centered[i]=(float)(input[i]-mean);
        float[] spectrum=Overtone.fft(centered),harmonics=new float[8];
        // YIN-style cumulative normalized difference; 2x box decimation, fixed comparison length.
        int stride=2, rate=RATE/stride, max=rate/65, min=rate/1100, length=N/stride-max-2;
        float[] down=new float[N/stride];double ac=0;for(int i=0;i<down.length;i++){down[i]=(centered[i*2]+centered[i*2+1])*.5f;ac+=down[i]*down[i];}
        float pitch=0,confidence=0;
        if(ac/down.length>0.000015){
            double[] d=new double[max+2];double cumulative=0;
            for(int lag=1;lag<=max+1;lag++){double diff=0;for(int i=0;i<length;i++){double delta=down[i]-down[i+lag];diff+=delta*delta;}cumulative+=diff;d[lag]=cumulative>1e-15?diff*lag/cumulative:1;}
            int found=-1;for(int lag=min;lag<=max;lag++)if(d[lag]<.18){while(lag<max&&d[lag+1]<d[lag])lag++;found=lag;break;}
            if(found>=0){double a=d[found-1],b=d[found],c=d[found+1],den=a-2*b+c;double offset=Math.abs(den)>1e-12?Math.max(-.5,Math.min(.5,.5*(a-c)/den)):0;pitch=(float)(rate/(found+offset));confidence=(float)Math.max(0,1-b);}
        }
        if(pitch>0){for(int h=1;h<=8;h++){double bin=pitch*h*N/RATE;if(bin>=spectrum.length-1)break;int k=(int)Math.round(bin);float peak=0;for(int j=Math.max(1,k-1);j<=Math.min(spectrum.length-1,k+1);j++)peak=Math.max(peak,spectrum[j]);harmonics[h-1]=peak;}}
        return new Reading(rms,pitch,confidence,spectrum,harmonics);
    }
    static final class History {
        final ArrayDeque<Point> points=new ArrayDeque<>(); int limit=120;
        void resize(int n){limit=Math.max(10,Math.min(500,n));trim();}
        void trim(){while(points.size()>limit)points.removeFirst();}
        void clear(){points.clear();}
        void add(Reading r){while(points.size()>=limit)points.removeFirst();double a=r.rms(),aa=a*a,p=r.pitch(),pp=p*p;int n=1,np=p>0?1:0;for(Point t:points){a+=t.rms;aa+=t.rms*t.rms;n++;if(t.pitch>0){p+=t.pitch;pp+=t.pitch*t.pitch;np++;}}points.add(new Point(r.pitch,r.rms,np>0?(float)Math.sqrt(Math.max(0,pp/np-Math.pow(p/np,2))):0,(float)Math.sqrt(Math.max(0,aa/n-Math.pow(a/n,2)))));}
        List<Point> snapshot(){return List.copyOf(points);}
    }
    static final class Analyzer {
        final AtomicReference<float[]> mix=new AtomicReference<>(), mic=new AtomicReference<>();
        volatile Reading mixReading=Reading.empty(),micReading=Reading.empty(); volatile long mixSeq,micSeq; volatile boolean running=true;
        void start(){Thread t=new Thread(()->{while(running){float[] x=mix.getAndSet(null);if(x!=null){mixReading=analyze(x);mixSeq++;}x=mic.getAndSet(null);if(x!=null){micReading=analyze(x);micSeq++;}try{Thread.sleep(12);}catch(InterruptedException e){return;}}},"telemetry-analysis");t.setDaemon(true);t.start();}
    }
    static final class View extends JPanel {
        final Overtone.Engine engine; final History history=new History(); final Plot plot=new Plot();
        final JComboBox<String> source=new JComboBox<>(new String[]{"Microphone","Live mix"});
        final JLabel summary=new JLabel("Enable microphone or select Live mix."), targetLabel=new JLabel("Target 220 Hz"), histLabel=new JLabel("History 120 frames");
        final JSlider target=new JSlider(65,1100,220),window=new JSlider(10,500,120);
        final JToggleButton reference=new JToggleButton("Hear target"); final JButton mic=new JButton("Enable mic");
        Reading current=Reading.empty(); long lastSeq=-1; boolean hadSignal=false;
        View(Overtone.Engine e){engine=e;setLayout(new BorderLayout(8,8));setBackground(Overtone.BG);
            JPanel toolbar=new JPanel(new FlowLayout(FlowLayout.LEFT,8,5));toolbar.add(new JLabel("Input"));toolbar.add(source);toolbar.add(mic);toolbar.add(reference);JButton match=new JButton("Match current pitch");toolbar.add(match);JButton clear=new JButton("Clear history");toolbar.add(clear);add(toolbar,BorderLayout.NORTH);
            JPanel bottom=new JPanel(new GridLayout(2,2,8,2));bottom.add(targetLabel);bottom.add(histLabel);bottom.add(target);bottom.add(window);JPanel footer=new JPanel(new BorderLayout());footer.add(summary,BorderLayout.NORTH);footer.add(bottom,BorderLayout.CENTER);add(footer,BorderLayout.SOUTH);add(plot,BorderLayout.CENTER);
            source.addActionListener(a->{history.clear();lastSeq=-1;hadSignal=false;});mic.addActionListener(a->{if(e.micOn)e.stopMic();else e.startMic();});target.addChangeListener(a->{targetLabel.setText("Target "+target.getValue()+" Hz");if(reference.isSelected())e.referenceHz=target.getValue();plot.repaint();});window.addChangeListener(a->{history.resize(window.getValue());histLabel.setText("History "+window.getValue()+" frames");plot.repaint();});reference.addActionListener(a->e.referenceHz=reference.isSelected()?target.getValue():0);match.addActionListener(a->{if(current.pitch>0)target.setValue(Math.round(current.pitch));});clear.addActionListener(a->{history.clear();plot.repaint();});
        }
        void update(){boolean useMic=source.getSelectedIndex()==0;boolean available=useMic?engine.micOn&&System.nanoTime()-engine.micTime<250_000_000L:engine.speaker!=null&&engine.speaker.isOpen();long seq=useMic?engine.telemetry.micSeq:engine.telemetry.mixSeq;
            mic.setText(engine.micOn?"Disable mic":"Enable mic");if(!available){if(hadSignal){current=Reading.empty();hadSignal=false;lastSeq=-1;}summary.setText(useMic?"Microphone inactive • enable it to see your voice":"Live mix unavailable • check audio output");plot.repaint();return;}
            hadSignal=true;if(seq==lastSeq)return;lastSeq=seq;current=useMic?engine.telemetry.micReading:engine.telemetry.mixReading;history.add(current);summary.setText(String.format(Locale.ROOT,"%s   |   RMS %.1f dBFS   |   %s",current.pitch>0?String.format(Locale.ROOT,"%.1f Hz • %s",current.pitch,note(current.pitch)):"No confident pitch",20*Math.log10(Math.max(1e-6,current.rms)),current.pitch>0?String.format(Locale.ROOT,"Confidence %.0f%%",current.confidence*100):"Unvoiced / quiet / complex signal"));plot.repaint();}
        void releaseReference(){reference.setSelected(false);engine.referenceHz=0;}
        static String note(float p){int n=(int)Math.round(69+12*Math.log(p/440)/Math.log(2));return Overtone.NOTES[Math.floorMod(n,12)]+(n/12-1);}
        final class Plot extends JPanel{
            final Color cyan=new Color(105,213,193),gold=new Color(245,192,112),blue=new Color(129,169,249),pink=new Color(245,132,155),grid=new Color(57,68,86);
            Plot(){setBackground(Overtone.BG);setPreferredSize(new Dimension(650,430));}
            protected void paintComponent(Graphics raw){super.paintComponent(raw);Graphics2D g=(Graphics2D)raw.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);int gap=9,w=(getWidth()-gap*4)/3,h=(getHeight()-gap*4)/3;if(w<60||h<50){g.dispose();return;}List<Point> ps=history.snapshot();
                Rectangle a=rect(0,0,w,h,gap),b=rect(1,0,w,h,gap),c=rect(2,0,w,h,gap),d=rect(0,1,w,h,gap),e=rect(1,1,w,h,gap),f=rect(2,1,w,h,gap),j=rect(0,2,w,h,gap),k=rect(1,2,w,h,gap),l=rect(2,2,w,h,gap);
                trajectory(g,panel(g,a,"Pitch / amplitude"),ps);harmonics(g,panel(g,b,"Harmonic balance"));line(g,panel(g,c,"Amplitude stability"),ps,3,pink);line(g,panel(g,d,"Amplitude • RMS"),ps,1,cyan);line(g,panel(g,e,"Pitch stability • Hz"),ps,2,pink);line(g,panel(g,f,"Pitch • Hz"),ps,0,blue);bars(g,panel(g,j,"Frequency distribution"));gauge(g,panel(g,k,"Target pitch"));harmonicBars(g,panel(g,l,"Harmonics 1–8"));g.dispose();}
            Rectangle rect(int col,int row,int w,int h,int gap){return new Rectangle(gap+col*(w+gap),gap+row*(h+gap),w,h);}
            Rectangle panel(Graphics2D g,Rectangle r,String title){g.setColor(Overtone.PANEL);g.fillRoundRect(r.x,r.y,r.width,r.height,12,12);g.setColor(Overtone.INK);g.setFont(new Font("SansSerif",Font.BOLD,12));g.drawString(title,r.x+9,r.y+16);return new Rectangle(r.x+9,r.y+25,r.width-18,r.height-33);}
            float val(Point p,int field){return switch(field){case 0->p.pitch;case 1->p.rms;case 2->p.pitchStd;default->p.rmsStd;};}
            void axes(Graphics2D g,Rectangle r){g.setColor(grid);for(int i=0;i<=4;i++){int y=r.y+i*r.height/4;g.drawLine(r.x,y,r.x+r.width,y);}}
            void line(Graphics2D g,Rectangle r,List<Point> ps,int field,Color color){axes(g,r);float max=field==0?1100:field==1?.1f:field==2?20:.02f;for(Point p:ps)max=Math.max(max,val(p,field));g.setColor(color);int px=0,py=0;boolean previous=false;for(int i=0;i<ps.size();i++){float v=val(ps.get(i),field);if(field==0&&v<=0){previous=false;continue;}int x=r.x+i*r.width/Math.max(1,history.limit-1),y=r.y+r.height-(int)(r.height*v/max);if(previous)g.drawLine(px,py,x,y);px=x;py=y;previous=true;}g.setColor(Overtone.MUTED);g.setFont(new Font("SansSerif",0,10));g.drawString(String.format(Locale.ROOT,field%2==0?"%.0f":"%.3f",max),r.x+2,r.y+10);}
            void trajectory(Graphics2D g,Rectangle r,List<Point> ps){axes(g,r);Point prev=null;for(int i=0;i<ps.size();i++){Point p=ps.get(i);if(p.pitch<=0){prev=null;continue;}if(prev!=null){g.setColor(new Color(105,213,193,40+215*i/Math.max(1,ps.size())));g.drawLine(tx(r,prev),ty(r,prev),tx(r,p),ty(r,p));}prev=p;}if(prev!=null){g.setColor(cyan);g.fillOval(tx(r,prev)-3,ty(r,prev)-3,6,6);}}
            int tx(Rectangle r,Point p){return r.x+(int)(r.width*Math.max(0,Math.min(1,Math.log(p.pitch/65)/Math.log(1100.0/65))));}int ty(Rectangle r,Point p){return r.y+r.height-(int)(r.height*Math.min(1,p.rms/.25));}
            float maxH(){float m=1e-8f;for(float f:current.harmonics)m=Math.max(m,f);return m;}
            void harmonics(Graphics2D g,Rectangle r){int cx=r.x+r.width/2,cy=r.y+r.height/2,rad=Math.max(1,Math.min(r.width,r.height)/2-7);g.setColor(grid);g.drawOval(cx-rad,cy-rad,2*rad,2*rad);float max=maxH();for(int i=0;i<8;i++){double a=i*Math.PI/4-Math.PI/2;int x=cx+(int)(Math.cos(a)*rad),y=cy+(int)(Math.sin(a)*rad);g.setColor(grid);g.drawLine(cx,cy,x,y);g.setColor(gold);g.setStroke(new BasicStroke(3));g.drawLine(cx,cy,cx+(int)((x-cx)*current.harmonics[i]/max),cy+(int)((y-cy)*current.harmonics[i]/max));g.setStroke(new BasicStroke(1));}}
            void harmonicBars(Graphics2D g,Rectangle r){float max=maxH();for(int i=0;i<8;i++){int x=r.x+i*r.width/8,h=(int)((r.height-13)*current.harmonics[i]/max);g.setColor(gold);g.fillRect(x+2,r.y+r.height-13-h,Math.max(1,r.width/8-4),h);g.setColor(Overtone.MUTED);g.setFont(new Font("SansSerif",0,10));g.drawString(""+(i+1),x+3,r.y+r.height);}}
            void bars(Graphics2D g,Rectangle r){axes(g,r);int count=96;for(int i=0;i<count;i++){int bin=i+1;double db=20*Math.log10(Math.max(1e-7,current.spectrum[bin]));int h=(int)(r.height*Math.max(0,Math.min(1,(db+80)/80)));g.setColor(blue);int x=r.x+i*r.width/count;g.fillRect(x,r.y+r.height-h,Math.max(1,r.width/count),h);}}
            void gauge(Graphics2D g,Rectangle r){int cx=r.x+r.width/2,cy=r.y+r.height-19,rad=Math.max(1,Math.min(r.width/2-6,r.height-23));g.setColor(grid);g.drawArc(cx-rad,cy-rad,rad*2,rad*2,0,180);g.setColor(cyan);g.drawLine(cx,cy-rad,cx,cy-rad+7);g.setFont(new Font("SansSerif",0,11));if(current.pitch>0){double cents=1200*Math.log(current.pitch/target.getValue())/Math.log(2);double angle=Math.PI/2-Math.max(-1,Math.min(1,cents/100))*Math.PI/2;g.setColor(Math.abs(cents)<10?cyan:pink);g.setStroke(new BasicStroke(3));g.drawLine(cx,cy,cx+(int)(rad*Math.cos(angle)),cy-(int)(rad*Math.sin(angle)));g.setStroke(new BasicStroke(1));String s=String.format(Locale.ROOT,"%+.0f cents",cents);g.drawString(s,cx-g.getFontMetrics().stringWidth(s)/2,r.y+r.height-3);}else{g.setColor(Overtone.MUTED);g.drawString("No pitch",cx-23,r.y+r.height-3);}}
        }
    }
    static void test(){float[] x=new float[N];for(int i=0;i<N;i++)x[i]=(float)(.12*Math.sin(2*Math.PI*220*i/RATE)+.35*Math.sin(2*Math.PI*440*i/RATE));Reading r=analyze(x);if(Math.abs(r.pitch-220)>3||r.harmonics[1]<=r.harmonics[0])throw new AssertionError("harmonic pitch "+r.pitch);if(analyze(new float[N]).pitch!=0)throw new AssertionError("silence");Random rnd=new Random(7);for(int i=0;i<N;i++)x[i]=rnd.nextFloat()*.2f-.1f;if(analyze(x).pitch!=0)throw new AssertionError("noise");for(double hz:new double[]{70,110,440,1000}){for(int i=0;i<N;i++)x[i]=(float)(.2*Math.sin(2*Math.PI*hz*i/RATE)+.15);if(Math.abs(analyze(x).pitch-hz)>4)throw new AssertionError("pitch "+hz+" got "+analyze(x).pitch);}History h=new History();h.resize(10);for(int i=0;i<12;i++)h.add(r);if(h.points.size()!=10||h.points.getLast().pitchStd>.1)throw new AssertionError("history");System.out.println("PASS: telemetry pitch, harmonics, DC offset, noise/silence, bounded history");}
}
