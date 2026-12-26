package com.altroz.nowplaying;
import java.util.*;
/** Run on the Mac: common words, against the way they are usually typed. */
public class RomanTest {
    static int ok, bad; static void is(String a, String w) { String g = Roman.word(a); if (g.equals(w)) ok++; else { bad++; System.out.println("WRONG " + a + ": got " + g + ", wanted " + w); } }
    public static void main(String[] v) {
        String[] p = {"ਚੰਨ chann","ਦੀ di","ਕੁੜੀ kudi","ਬੱਦਲ਼ਾਂ baddalaan","ਬਹਿਣ behn","ਸਾਰੇ saare","ਤੈਨੂੰ tainu","ਬਿਜਲੀ bijli","ਕਹਿਣ kehn","ਜੀਹਦੇ jeehde","ਉੱਤੇ utte","ਗਿਰਦੀ girdi","ਬਚਦਾ bachda","ਵੀ vi","ਕੱਖ kakh","ਨਈਂ nayin","ਤਾਰੇ taare","ਡਰ dar","ਕੇ ke","ਰਹਿਣ rehn","ਮੈਨੂੰ mainu","ਨੂੰ nu","ਮੁੰਡਾ munda","ਯਾਰ yaar","ਨੱਚ nach","ਨੱਚਦੀ nachdi","ਲੱਗਦਾ lagda","ਅੱਖ akh","ਅੱਖੀਆਂ akkhiyaan","ਸੋਹਣੀ sohni","ਮਾਹੀ maahi","ਕੁੜੀਆਂ kudiyaan","ਆਇਆ aaya","ਹੋਇਆ hoya","ਪਿਆਰ pyaar","ਰੰਗ rang","ਦਿਲ dil","ਤੇਰੇ tere","ਉਹ oh","ਇਹ eh","ਕਿਹੜਾ kehda","ਹਾਂ haan","ਸ਼ਹਿਰ shehr","ਜ਼ਿੰਦਗੀ zindagi","ਗੱਲ gal","ਪੰਜਾਬੀ panjaabi","ਵਿੱਚ vich","ਕੋਈ koi","ਜਾਂਦਾ jaanda","ਲੰਮੇ lamme","ਕਿਉਂ kyon"};
        String[] h = {"मेरा mera","प्यार pyaar","दिल dil","है hai","हैं hain","में mein","मैं main","नहीं nahin","क्या kya","बातें baatein","अपना apna","धड़कन dhadkan","समझना samajhna","कमल kamal","कहना kehna","रहता rehta","यह yeh","वो wo","ज़िंदगी zindagi","मोहब्बत mohabbat","इश्क़ ishq","आज aaj","नाम naam","कोई koi","गई gayi","गए gaye","आई aayi","हुआ hua","तुझे tujhe","तुम tum","साथ saath","ख़्वाब khwaab","रंग rang","सूरज sooraj","चाँद chaand","जाना jaana","हूँ hoon","बिना bina","फिर phir","राहें raahein","कितना kitna","पागल paagal","कहानियाँ kahaaniyaan","आँखें aankhein","सपने sapne","दुनिया duniya","ज्ञान gyaan"};
        for (String[] a : new String[][]{p, h}) for (String s : a) { int i = s.indexOf(' '); is(s.substring(0, i), s.substring(i + 1)); }
        if (Roman.line("ਸਾਰੇ ਤੈਨੂੰ \"ਬਿਜਲੀ\", Hello।").equals("Saare tainu \"bijli\", Hello")) ok++; else { bad++; System.out.println("WRONG line: " + Roman.line("ਸਾਰੇ ਤੈਨੂੰ \"ਬਿਜਲੀ\", Hello।")); }
        List<String> l = Arrays.asList("ਸਾਰੇ ਤੈਨੂੰ", "Hey"); if (Roman.script(l) == Roman.INDIC && Roman.script(Arrays.asList("یہ ایک")) == Roman.ARABIC && Roman.script(Arrays.asList("Pal pal", "café")) == Roman.LATIN && Roman.script(Arrays.asList("♪")) == Roman.LATIN) ok++; else { bad++; System.out.println("WRONG script"); }
        if (Roman.english(Arrays.asList("All of them call you lightning and they fear the sky")) && !Roman.english(Arrays.asList("Saare tainu bijli kehn, is dil ko me to"))) ok++; else { bad++; System.out.println("WRONG english"); }
        System.out.println("Roman: " + ok + " right, " + bad + " wrong");
    }
}
