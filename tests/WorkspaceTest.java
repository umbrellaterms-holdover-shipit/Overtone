import javax.swing.*;import java.awt.*;import java.awt.image.BufferedImage;import java.io.*;import javax.sound.sampled.*;
public class WorkspaceTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File f=File.createTempFile("wave", ".wav");f.deleteOnExit();byte[] pcm={0,0,0,64,0,(byte)128,0,0};try(AudioInputStream in=new AudioInputStream(new ByteArrayInputStream(pcm),new AudioFormat(48000,16,1,true,false),4)){AudioSystem.write(in,AudioFileFormat.Type.WAVE,f);}
 final Overtone[] w=new Overtone[1];final AudioSources.Source[] file=new AudioSources.Source[1];
 SwingUtilities.invokeAndWait(()->{Overtone o=w[0]=new Overtone();o.timer.stop();Overtone.ProcessorPane a=o.active,b=o.addProcessor(Overtone.Side.RIGHT),c=o.addProcessor(Overtone.Side.BELOW);check(o.sources.defaultMic().users==3);check(o.root instanceof JSplitPane);check(a.getParent()==o.root);check(b.getParent()==c.getParent());file[0]=o.sources.wav(f);b.setSource(file[0]);check(o.sources.defaultMic().users==2);o.move(a,c,Overtone.Side.ABOVE);check(o.panes.size()==3);check(a.getParent()==c.getParent());o.close(c);check(o.panes.size()==2);check(o.sources.defaultMic().users==1);o.close(a);check(o.root==b);check(o.sources.defaultMic().users==0);check(b.source==file[0]);check(o.sources.wav(f)==file[0]);});
 for(int i=0;i<100&&file[0].frame.length==0;i++)Thread.sleep(20);
 SwingUtilities.invokeAndWait(()->{check(file[0].frame.length==4);check(file[0].frame[1]==.5f&&file[0].frame[2]==-1);Overtone o=w[0];o.active.graph.setSize(600,300);o.active.graph.paint(new BufferedImage(600,300,BufferedImage.TYPE_INT_ARGB).getGraphics());o.close(o.active);check(o.root==null&&o.active==null);o.addProcessor(Overtone.Side.RIGHT);check(o.root==o.active);o.disposeWorkspace();});System.out.println("Workspace checks passed");System.exit(0);
 }
}
