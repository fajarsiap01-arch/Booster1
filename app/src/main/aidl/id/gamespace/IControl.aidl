package id.gamespace;
interface IControl {
 String mode(String pkg, boolean performance);
 String sample(String pkg);
 String downscale(String pkg, String scale);
 String clocks(boolean lock);
 String capabilities();
 void destroy();
}
