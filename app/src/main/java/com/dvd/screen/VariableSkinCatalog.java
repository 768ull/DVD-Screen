package com.dvd.screen;

import android.graphics.Color;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Offline skin catalogue. Visual marks are rendered locally by DvdBounceView. */
final class VariableSkinCatalog {
    static final class Item {
        final String id, title, kind; final int color;
        Item(String id,String title,String kind,int color){
            this.id=id;this.title=title;this.kind=kind;this.color=color;
        }
    }
    static final class Category {
        final String id,title,description,mark; final int color; final Item[] items;
        Category(String id,String title,String description,String mark,int color,Item[] items){
            this.id=id;this.title=title;this.description=description;this.mark=mark;
            this.color=color;this.items=items;
        }
    }
    private static final String[] GOOGLE = {
        "Google Play services",
        "YouTube",
        "Speech Recognition & Synthesis",
        "Google Chrome",
        "Google Maps",
        "Gmail",
        "Google",
        "Android Accessibility Suite",
        "Android System WebView",
        "Android Switch",
        "Google Photos",
        "Google Drive",
        "Google Meet",
        "Gboard - the Google Keyboard",
        "Android Auto",
        "Google TV",
        "Google Messages",
        "Digital Wellbeing",
        "Google Calendar",
        "YouTube Music",
        "Google Play Services for AR",
        "Files by Google",
        "Carrier Services",
        "Android System Intelligence",
        "Private Compute Services",
        "Contacts",
        "Google Assistant",
        "Google Play Games",
        "Phone by Google",
        "Google News - Daily Headlines",
        "Google Keep - Notes and lists",
        "Google Lens",
        "Google Play Books & Audiobooks",
        "Google One",
        "Calculator",
        "Android System Key Verifier",
        "Android System SafetyCore",
        "Clock",
        "Cross-Device Services",
        "Android Developer Verifier",
        "Switch Access",
        "Google Go",
        "Google Gemini",
        "Google Assistant Go",
        "System parental controls",
        "Google Wallet",
        "Google Pay: Save and Pay",
        "Google Docs",
        "Gallery",
        "Voice Access",
        "Google Sheets",
        "Google's Find Hub",
        "Google Home",
        "Google Translate",
        "Google Slides",
        "Wallpapers",
        "Google Maps Go",
        "Gmail Go",
        "YouTube Kids",
        "Health Connect",
        "Navigation for Google Maps Go",
        "Google Earth",
        "Google app for Android TV",
        "YouTube for Android TV",
        "Google Cast",
        "Android TV Remote Service",
        "TV Setup",
        "Android Device Policy",
        "YouTube Music",
        "Sound Amplifier",
        "Snapseed",
        "Google Classroom",
        "YouTube Studio",
        "Android TV Core Services",
        "Backdrop Daydream",
        "Google Fit: Activity Tracking",
        "Google Authenticator",
        "Google Health (Fitbit)",
        "Android TV Home",
        "Photomath",
        "Google Family Link",
        "Google TV Home",
        "Google TV Ambient Mode",
        "Android TV Launcher",
        "Google Pixel Buds",
        "Google Kids Space",
        "Pixel Camera Services",
        "Family Link parental controls",
        "Google Opinion Rewards",
        "Wear OS by Google Smartwatch",
        "Chrome Beta",
        "Google Pay for Business",
        "Google Gemini on Wear OS",
        "Google Chat",
        "Health Services",
        "YouTube Kids for Android TV",
        "YouTube Music for Chromebook",
        "Google Play services for payments",
        "PhotoScan by Google Photos",
        "ProtoLayout Renderer",
        "Android Pulse",
        "Live Channels",
        "Gemini Notebook",
        "Android CallCore",
        "Google Ads",
        "Google Voice",
        "DfuService",
        "Google Tasks",
        "Cardboard",
        "Chrome Remote Desktop",
        "Watch Face Push API",
        "Chrome Dev",
        "YouTube TV: Live TV & more",
        "Google Pixel Watch",
        "YouTube TV: Live TV & more",
        "Read Along by Google",
        "Google Fi Wireless",
        "YouTube Create: Video editor",
        "Blogger",
        "Google Arts & Culture",
        "Google Cloud",
        "Google Analytics",
        "Google Admin",
        "Google Gemini – in the car",
        "Google Automotive App Host",
        "Chrome Canary (Unstable)",
        "Google Automotive Keyboard",
        "Android Market",
        "Family Link Manager",
        "Google Play Console",
        "Toontastic 3D",
        "Google Gemini Enterprise",
        "Weather",
        "Google Finance",
        "Wear OS System UI",
        "Google Pixel Watch Faces",
        "Pixel Audio Services",
        "Android Auto Receiver",
        "Accessibility Scanner",
        "Google Pixel Watch Services",
        "Pixel Watch Management Service",
        "Android System WebView Dev",
        "YouTube",
        "Android System WebView Beta",
        "Reading mode",
        "Crowdsource",
        "Android System WebView Canary",
        "Action Blocks",
        "Device Utility",
        "Google I/O 2019",
        "Lookout - Assisted vision",
        "Google Cloud Search",
        "Test DPC",
        "Fast Pair Validator",
        "Instant Games",
        "Voice Action Services",
        "ID Verify",
        "Creative Preview",
        "Screenwise Meter",
        "GameSnacks",
        "Looker",
        "Google Health Studies",
        "Fitbit Ace",
        "Google Arts & Culture VR",
        "Compose Material Catalog",
        "Google AIY Projects",
        "Online Insights Study",
        "Device Lock Controller",
        "Play Billing Lab",
        "Project Baseline",
        "Camera App",
        "Viewer",
        "Likeness (beta)",
        "Project Relate",
        "Desktop System Intelligence",
        "Immersive View for Android XR",
        "Look up",
        "Jelly Jam",
        "Magic Pointer",
        "YouTube",
        "Device Usage Study",
        "Scene Viewer XR",
        "Google Antigravity",
        "Text",
        "Fitbit Ace Arcade",
        "Smartband Experience",
        "PC Connect (Beta)",
        "EHS Link Hub",
        "Pixel Dive Connector",
        "Debug Dispatch",
        "Motion Sense Bridge",
        "Pixel Camera",
        "Android AICore",
        "My Pixel app",
        "Pixel Thermometer",
        "Pixel Studio",
        "Security Hub",
        "Magnifier",
        "Pixel Screenshots"
    };
    private static final String[] MICROSOFT = {
        "Microsoft Outlook",
        "Microsoft Copilot",
        "Microsoft Teams",
        "Microsoft OneDrive",
        "Microsoft Authenticator",
        "Microsoft Word",
        "Microsoft Edge",
        "Microsoft Excel",
        "Link to Windows",
        "Xbox",
        "Microsoft PowerPoint",
        "Microsoft Bing",
        "Microsoft OneNote",
        "Microsoft Launcher",
        "Intune Company Portal",
        "Microsoft To Do",
        "Microsoft Solitaire Collection",
        "Windows App",
        "MSN",
        "Power Apps",
        "Microsoft Translator",
        "Windows",
        "Microsoft 365",
        "Microsoft Access",
        "Microsoft Bookings",
        "Microsoft Clipchamp",
        "Microsoft Designer",
        "Microsoft Delve",
        "Microsoft Defender",
        "Microsoft Forms",
        "Microsoft Lists",
        "Microsoft Loop",
        "Microsoft Planner",
        "Microsoft Project",
        "Microsoft Publisher",
        "Microsoft SharePoint",
        "Microsoft Stream",
        "Microsoft Visio",
        "Microsoft Whiteboard",
        "Microsoft Power Automate",
        "Microsoft Power BI",
        "Microsoft Power Pages",
        "Microsoft Power Virtual Agents",
        "Microsoft Teams Rooms",
        "Microsoft Family Safety",
        "Microsoft Lens",
        "Microsoft SwiftKey",
        "Microsoft Start",
        "Microsoft Store",
        "Paint",
        "Notepad",
        "Photos",
        "Windows Media Player",
        "Windows Terminal",
        "Snipping Tool",
        "Phone Link",
        "Remote Desktop",
        "OneDrive for Windows",
        "Xbox Game Bar",
        "Xbox Cloud Gaming"
    };
    private static final Category[] CATEGORIES = {
        new Category("google","Google","Apps Android da Google LLC","G",Color.rgb(66,133,244),items("google",GOOGLE)),
        new Category("microsoft","Microsoft","Apps mobile, Windows e Xbox","M",Color.rgb(0,120,212),items("microsoft",MICROSOFT)),
        new Category("playstation","PlayStation","Consoles e serviços PlayStation","PS",Color.rgb(0,83,159),items("playstation",new String[]{
            "PlayStation","PlayStation 2","PlayStation 3","PlayStation Portable","PlayStation Vita","PlayStation 4","PlayStation 5","PlayStation Network","PlayStation VR","PlayStation VR2"
        })),
        new Category("nintendo","Nintendo","Consoles e sistemas Nintendo","N",Color.rgb(230,0,18),items("nintendo",new String[]{
            "Nintendo","Nintendo Entertainment System","Super Nintendo","Nintendo 64","Nintendo GameCube","Nintendo Wii","Nintendo Wii U","Nintendo Switch","Nintendo Switch 2","Game Boy","Game Boy Color","Game Boy Advance","Nintendo DS","Nintendo 3DS","Famicom","Super Famicom"
        })),
        new Category("sega","SEGA","Consoles e plataformas SEGA","SEGA",Color.rgb(0,94,184),items("sega",new String[]{
            "SEGA","SG-1000","Master System","Mega Drive / Genesis","SEGA CD","SEGA 32X","Game Gear","SEGA Saturn","Dreamcast","SEGA Arcade"
        })),
        new Category("bluray","Blu-ray","Formatos de disco Blu-ray","BD",Color.rgb(36,107,194),items("bluray",new String[]{
            "Blu-ray Disc","Blu-ray BD-ROM","Blu-ray BD-R","Blu-ray BD-RE","Ultra HD Blu-ray","Blu-ray 3D","Blu-ray Data Disc"
        })),
        new Category("dvd-cd","DVD / CD","Skins clássicas do DVD Screen","DVD",Color.rgb(35,139,255),items("dvd-cd",new String[]{
            "DVD Video","DVD Clássico","DVD Video (Alt)","Disco DVD","Disco CD"
        }))
    };
    private VariableSkinCatalog(){}

    private static Item[] items(String category,String[] names){
        Item[] out=new Item[names.length]; Map<String,Integer> seen=new HashMap<>();
        for(int i=0;i<names.length;i++){
            String slug=slug(names[i]); int n=seen.containsKey(slug)?seen.get(slug)+1:1;
            seen.put(slug,n);
            out[i]=new Item(category+"-"+slug+(n>1?"-"+n:""),names[i],
                    kind(category,names[i]),color(category,names[i],i));
        }
        return out;
    }
    private static String slug(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$","");
    }
    private static String kind(String c,String name){
        String s=name.toLowerCase(Locale.ROOT);
        if("playstation".equals(c)||"nintendo".equals(c)||"sega".equals(c)
                ||"bluray".equals(c)||"dvd-cd".equals(c)) return c.equals("dvd-cd")?"disc":c;
        if("microsoft".equals(c)){
            if(s.contains("xbox"))return "xbox"; if(s.equals("windows")||s.contains("windows app"))return "windows";
            if(s.contains("word"))return "word";if(s.contains("excel"))return "excel";
            if(s.contains("powerpoint"))return "powerpoint";if(s.contains("outlook"))return "outlook";
            if(s.contains("teams"))return "teams";if(s.contains("onedrive"))return "onedrive";
            if(s.contains("edge"))return "edge";if(s.contains("copilot"))return "copilot";
            if(s.contains("onenote"))return "onenote";if(s.contains("authenticator"))return "authenticator";
            return "microsoft-app";
        }
        if(s.contains("youtube"))return "youtube";if(s.contains("chrome"))return "chrome";
        if(s.equals("google")||s.startsWith("google play services"))return "google";
        if(s.contains("gmail"))return "gmail";if(s.contains("maps")||s.contains("find hub"))return "maps";
        if(s.contains("photos")||s.contains("gallery"))return "photos";if(s.contains("drive")||s.contains("files"))return "drive";
        if(s.contains("calendar"))return "calendar";if(s.contains("meet")||s.contains("chat"))return "meet";
        if(s.contains("docs"))return "docs";if(s.contains("sheets"))return "sheets";if(s.contains("slides"))return "slides";
        if(s.contains("wallet")||s.contains("pay"))return "wallet";if(s.contains("authenticator"))return "authenticator";
        if(s.contains("gemini"))return "gemini";if(s.contains("translate"))return "translate";
        if(s.contains("earth"))return "earth";if(s.contains("keep"))return "keep";if(s.contains("lens"))return "lens";
        if(s.contains("play games"))return "games";if(s.contains("phone"))return "phone";if(s.contains("home"))return "home";
        if(s.contains("clock")||s.equals("weather"))return "clock";if(s.contains("calculator"))return "calculator";
        return "google-app";
    }
    private static int color(String c,String name,int i){
        String s=name.toLowerCase(Locale.ROOT);
        if(s.contains("youtube"))return Color.rgb(255,0,0);
        if(s.contains("gmail"))return Color.rgb(234,67,53);
        if(s.contains("chrome"))return Color.rgb(66,133,244);
        if(s.contains("maps")||s.contains("photos"))return Color.rgb(52,168,83);
        if(s.contains("drive"))return Color.rgb(15,157,88);
        if(s.contains("gemini"))return Color.rgb(138,98,255);
        if("google".equals(c))return Color.rgb(66,133,244);
        if("microsoft".equals(c)){
            if(s.contains("excel"))return Color.rgb(16,124,65);if(s.contains("powerpoint"))return Color.rgb(208,69,37);
            if(s.contains("word"))return Color.rgb(43,87,154);if(s.contains("xbox"))return Color.rgb(16,124,16);
            if(s.contains("windows"))return Color.rgb(0,120,215);if(s.contains("teams"))return Color.rgb(98,100,167);
            return Color.rgb(0,120,212);
        }
        if("playstation".equals(c))return Color.rgb(0,83,159);if("nintendo".equals(c))return Color.rgb(230,0,18);
        if("sega".equals(c))return Color.rgb(0,94,184);if("bluray".equals(c))return Color.rgb(36,107,194);
        if("dvd-cd".equals(c))return Color.rgb(35,139,255);
        int[][] p={{66,133,244},{52,168,83},{251,188,5},{234,67,53},{0,172,193},{124,77,255},{0,150,136},{233,30,99}};
        int[] v=p[i%p.length];return Color.rgb(v[0],v[1],v[2]);
    }
    static int categoryCount(){return CATEGORIES.length;}
    static Category category(int i){return i>=0&&i<CATEGORIES.length?CATEGORIES[i]:null;}
    static Item item(int c,int i){Category x=category(c);return x!=null&&i>=0&&i<x.items.length?x.items[i]:null;}
    static int itemCount(int c){Category x=category(c);return x==null?0:x.items.length;}
    static Item find(String id){
        if(id==null||id.isEmpty())return null;
        for(Category c:CATEGORIES)for(Item i:c.items)if(i.id.equals(id))return i;
        return null;
    }
    static float aspect(Item i){
        if(i==null)return 1f;
        return ("playstation".equals(i.kind)||"nintendo".equals(i.kind)||"sega".equals(i.kind)
                ||"bluray".equals(i.kind)||"windows".equals(i.kind)||"xbox".equals(i.kind))?1.9f:1f;
    }
}
