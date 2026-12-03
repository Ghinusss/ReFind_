package com.example.refind;
import org.json.JSONException;
import org.json.JSONObject;

/** One lost or found report. */
public class Item {
    public static final String LOST = "LOST", FOUND = "FOUND";
    /** Claim state: OPEN = nobody claimed it, PENDING = a claim waits for review, RETURNED = handed back. */
    public static final String OPEN = "OPEN", PENDING = "PENDING", RETURNED = "RETURNED";
    private final String id, name, category, location, description, status, reportedBy, photoUrl, ownerUid, state, claimId;
    private final long reportedAt;
    public Item(String id, String name, String category, String location, String description,
                String status, String reportedBy, long reportedAt, String photoUrl) {
        this(id,name,category,location,description,status,reportedBy,reportedAt,photoUrl,"");
    }
    public Item(String id, String name, String category, String location, String description,
                String status, String reportedBy, long reportedAt, String photoUrl, String ownerUid) {
        this(id,name,category,location,description,status,reportedBy,reportedAt,photoUrl,ownerUid,OPEN,"");
    }
    public Item(String id, String name, String category, String location, String description,
                String status, String reportedBy, long reportedAt, String photoUrl, String ownerUid,
                String state, String claimId) {
        this.state=PENDING.equals(state)?PENDING:RETURNED.equals(state)?RETURNED:OPEN; this.claimId=safe(claimId);
        this.id=safe(id); this.name=safe(name); this.category=safe(category); this.location=safe(location);
        this.description=safe(description); this.status=LOST.equals(status)?LOST:FOUND;
        this.reportedBy=safe(reportedBy); this.reportedAt=reportedAt;
        this.photoUrl=(photoUrl==null||photoUrl.isEmpty())?null:photoUrl; this.ownerUid=safe(ownerUid);
    }
    private static String safe(String s){return s==null?"":s;}
    public String getId(){return id;} public String getName(){return name;} public String getCategory(){return category;}
    public String getLocation(){return location;} public String getDescription(){return description;}
    public String getStatus(){return status;} public String getReportedBy(){return reportedBy;}
    public long getReportedAt(){return reportedAt;} public String getPhotoUrl(){return photoUrl;}
    public String getOwnerUid(){return ownerUid;} public boolean isLost(){return LOST.equals(status);}
    public String getState(){return state;} public String getClaimId(){return claimId;}
    public boolean isOpen(){return OPEN.equals(state);} public boolean isPending(){return PENDING.equals(state);}
    public boolean isReturned(){return RETURNED.equals(state);}
    public String getTimeAgo(){
        long mins=Math.max(0,(System.currentTimeMillis()-reportedAt)/60000L);
        if(mins<1)return "Just now"; if(mins<60)return mins+" min ago";
        long hrs=mins/60; if(hrs<24)return hrs+(hrs==1?" hr ago":" hrs ago");
        long days=hrs/24; return days==1?"Yesterday":days+" days ago";
    }
    public int getIconRes(){switch(category){case "ID Cards":return R.drawable.ic_cat_id;case "Bags":return R.drawable.ic_cat_bag;
        case "Wallets":return R.drawable.ic_cat_wallet;case "Keys":return R.drawable.ic_cat_key;
        case "Gadgets":return R.drawable.ic_cat_gadget;case "Umbrellas":return R.drawable.ic_cat_umbrella;
        default:return R.drawable.ic_cat_other;}}
    JSONObject toJson() throws JSONException {
        JSONObject o=new JSONObject(); o.put("id",id);o.put("name",name);o.put("category",category);o.put("location",location);
        o.put("description",description);o.put("status",status);o.put("reportedBy",reportedBy);o.put("reportedAt",reportedAt);
        o.put("photoUrl",photoUrl==null?"":photoUrl);o.put("ownerUid",ownerUid);
        o.put("state",state);o.put("claimId",claimId);return o;
    }
    static Item fromJson(JSONObject o){return new Item(o.optString("id"),o.optString("name"),o.optString("category"),
            o.optString("location"),o.optString("description"),o.optString("status",FOUND),o.optString("reportedBy"),
            o.optLong("reportedAt",System.currentTimeMillis()),o.optString("photoUrl",""),o.optString("ownerUid",""),
            o.optString("state",OPEN),o.optString("claimId",""));}
}