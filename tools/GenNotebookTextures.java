import java.awt.image.BufferedImage;import java.io.*;import java.util.zip.ZipFile;import javax.imageio.ImageIO;
/** Notebook variants A/B/C; B was chosen (alchemist_notebook.png). */
public class GenNotebookTextures{
 static ZipFile jar;
 static BufferedImage tex(String p)throws Exception{try(var in=jar.getInputStream(jar.getEntry("assets/minecraft/textures/"+p+".png"))){var s=ImageIO.read(in);var o=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<16;y++)for(int x=0;x<16;x++)o.setRGB(x,y,s.getRGB(x,y));return o;}}
 public static void main(String[] a)throws Exception{jar=new ZipFile(a[0]);
  // A: vanilla book, cover recoloured to deep purple, small green flask stamped on the cover
  var A=tex("item/book");
  for(int y=0;y<16;y++)for(int x=0;x<16;x++){int c=A.getRGB(x,y);if((c>>>24)==0)continue;int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
   if(r>g+25&&r>b+25){float l=(r*0.5f+g*0.3f+b*0.2f)/160f;A.setRGB(x,y,0xFF000000|(clamp(l*110)<<16)|(clamp(l*55)<<8)|clamp(l*140));}}
  int[][] flask={{0,0,0xFFA07040},{0,1,0xFFCFE8EF},{-1,2,0xFFCFE8EF},{0,2,0xFF5FD06A},{1,2,0xFFCFE8EF},{-1,3,0xFF5FD06A},{0,3,0xFF5FD06A},{1,3,0xFF5FD06A}};
  for(var f:flask)A.setRGB(6+f[0],5+f[1],f[2]);
  ImageIO.write(A,"png",new File("A.png"));
  // B: vanilla book and quill with a small green potion in the corner
  var B=tex("item/writable_book");var pot=tex("item/potion");var ov=tex("item/potion_overlay");
  for(int y=0;y<8;y++)for(int x=0;x<8;x++){int best=0;
   for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){int sx=x*2+dx,sy=y*2+dy;int o=ov.getRGB(sx,sy);int p=pot.getRGB(sx,sy);
    int c=0;if((o>>>24)>0){int l=(o>>16)&255;c=0xFF000000|((l*95/255)<<16)|((l*208/255)<<8)|(l*106/255);} if((p>>>24)>0)c=p; if((c>>>24)>0)best=c;}
   if(best!=0)B.setRGB(8+x,8+y,best);}
  ImageIO.write(B,"png",new File("B.png"));
  // C: hand-drawn leather notebook with a strap and a green flask on the cover
  String[] g={"................","..###########...","..#cooooooos#p#.","..#ooookooos#p#.","..#oooogooos#p#.","..#ooogggoos#p#.","..#ooglllgos#p#.","..#ooglllgos#p#.","..#oogggggos#p#.","..#oooooooos#p#.","..#oooooooos#p#.","..#oooooooos#p#.","..#cooooooos#p#.","..###########p#.","...###########..","................"};
  var C=new BufferedImage(16,16,BufferedImage.TYPE_INT_ARGB);
  for(int y=0;y<16;y++){if(g[y].length()!=16)throw new RuntimeException("row "+y);for(int x=0;x<16;x++){int c=switch(g[y].charAt(x)){case '#'->0xFF2B1A10;case 'o'->0xFF6B3E26;case 'c'->0xFFE0B040;case 's'->0xFF3A2214;case 'p'->0xFFE9E0C9;case 'k'->0xFFA07040;case 'g'->0xFFCFE8EF;case 'l'->0xFF5FD06A;default->0;};C.setRGB(x,y,c);}}
  ImageIO.write(C,"png",new File("C.png"));}
 static int clamp(float v){return Math.max(0,Math.min(255,Math.round(v)));}}
