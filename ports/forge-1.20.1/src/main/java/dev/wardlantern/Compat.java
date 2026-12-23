package dev.wardlantern;
final class Compat {
 static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
 static long clamp(long x,long a,long b){return Math.max(a,Math.min(x,b));}
 static float clamp(float x,float a,float b){return Math.max(a,Math.min(x,b));}
 static double clamp(double x,double a,double b){return Math.max(a,Math.min(x,b));}
 static int ceilDiv(int n,int d){return (n+d-1)/d;}
}
