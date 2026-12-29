package ir.ali.voicenote;
public class Asr {
    static { System.loadLibrary("voicenote"); }
    public native String nativeInit(String asr, String vad);
    public native String nativeTranscribe(float[] audio);
    public native String nativeLiveStart();
    public native String nativeLivePush(float[] chunk);
    public native String nativeLiveFinish();
}
