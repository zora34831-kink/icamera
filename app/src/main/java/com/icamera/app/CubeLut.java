package com.icamera.app;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class CubeLut {
 private final int size; private final float[] data;
 private CubeLut(int s,float[] d){size=s;data=d;}
 public static CubeLut read(InputStream in)throws Exception{
  BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));
  int s=0; List<Float> v=new ArrayList<>(); String line;
  while((line=r.readLine())!=null){line=line.trim();if(line.isEmpty()||line.startsWith("#")||line.startsWith("TITLE")||line.startsWith("DOMAIN_"))continue;
   if(line.startsWith("LUT_3D_SIZE")){s=Integer.parseInt(line.split("\\s+")[1]);if(s<2||s>65)throw new IllegalArgumentException("Ukuran LUT tidak didukung");continue;}
   String[] p=line.split("\\s+");if(p.length>=3)try{v.add(Float.parseFloat(p[0]));v.add(Float.parseFloat(p[1]));v.add(Float.parseFloat(p[2]));}catch(NumberFormatException ignored){}
  }
  if(s==0||v.size()!=s*s*s*3)throw new IllegalArgumentException("File .cube tidak lengkap");
  float[] d=new float[v.size()];for(int i=0;i<d.length;i++)d[i]=v.get(i);return new CubeLut(s,d);
 }
 private float at(int r,int g,int b,int c){return data[(((b*size)+g)*size+r)*3+c];}
 private float sample(float r,float g,float b,int c){
  float x=clamp(r)*(size-1),y=clamp(g)*(size-1),z=clamp(b)*(size-1);
  int x0=(int)x,y0=(int)y,z0=(int)z,x1=Math.min(size-1,(int)x+1),y1=Math.min(size-1,(int)y+1),z1=Math.min(size-1,(int)z+1);
  float fx=x-x0,fy=y-y0,fz=z-z0;
  float a=lerp(at(x0,y0,z0,c),at(x1,y0,z0,c),fx),b0=lerp(at(x0,y1,z0,c),at(x1,y1,z0,c),fx);
  float c0=lerp(at(x0,y0,z1,c),at(x1,y0,z1,c),fx),d=lerp(at(x0,y1,z1,c),at(x1,y1,z1,c),fx);
  return lerp(lerp(a,b0,fy),lerp(c0,d,fy),fz);
 }
 public Bitmap apply(Bitmap src){Bitmap out=src.copy(Bitmap.Config.ARGB_8888,true);int w=out.getWidth(),h=out.getHeight();int[] px=new int[w*h];out.getPixels(px,0,w,0,0,w,h);
  for(int i=0;i<px.length;i++){int p=px[i],a=p>>>24;float r=((p>>16)&255)/255f,g=((p>>8)&255)/255f,b=(p&255)/255f;
   px[i]=(a<<24)|(Math.round(clamp(sample(r,g,b,0))*255)<<16)|(Math.round(clamp(sample(r,g,b,1))*255)<<8)|Math.round(clamp(sample(r,g,b,2))*255);}
  out.setPixels(px,0,w,0,0,w,h);return out;}
 private static float clamp(float x){return Math.max(0,Math.min(1,x));}
 private static float lerp(float a,float b,float t){return a+(b-a)*t;}
}