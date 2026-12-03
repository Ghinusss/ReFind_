package com.example.refind;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONException;
import java.io.File;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Central data repository for reports, with an offline cache and authenticated Firestore requests. */
public final class ItemRepository {
    public static final String[] CATEGORIES={"ID Cards","Bags","Wallets","Keys","Gadgets","Umbrellas","Others"};
    public interface Callback { void onSuccess(); void onError(String message); }
    private static final String PREFS="refind_items", KEY_CACHE="cache";
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final List<Item> items=new ArrayList<>();
    private static SharedPreferences prefs;
    private static Context appContext;
    private ItemRepository(){}
    public static synchronized void init(Context context){
        if(prefs!=null)return; appContext=context.getApplicationContext();
        prefs=appContext.getSharedPreferences(PREFS,Context.MODE_PRIVATE);items.clear();
        try{JSONArray arr=new JSONArray(prefs.getString(KEY_CACHE,"[]"));for(int i=0;i<arr.length();i++)items.add(Item.fromJson(arr.getJSONObject(i)));}
        catch(JSONException e){items.clear();}
    }
    public static void refresh(Callback cb){io.execute(()->{try{
        List<Item> fresh=FirestoreApi.listReports(appContext); synchronized(ItemRepository.class){items.clear();items.addAll(fresh);saveCache();}
        main.post(cb::onSuccess);
    }catch(Exception e){String m=friendly(e);main.post(()->cb.onError(m));}});}
    public static void submit(String name,String category,String location,String description,String status,
                              String reportedBy,String localPhotoPath,Callback cb){io.execute(()->{try{
        String photoUrl=null;if(localPhotoPath!=null)photoUrl=ImgbbApi.uploadImage(new File(localPhotoPath));
        Item created=FirestoreApi.createReport(appContext,name,category,location,description,status,reportedBy,
                System.currentTimeMillis(),photoUrl);
        synchronized(ItemRepository.class){items.add(created);saveCache();}
        if(localPhotoPath!=null)new File(localPhotoPath).delete();main.post(cb::onSuccess);
    }catch(Exception e){String m=friendly(e);main.post(()->cb.onError(m));}});}
    public static void delete(String id,Callback cb){io.execute(()->{try{
        FirestoreApi.deleteReport(appContext,id);synchronized(ItemRepository.class){
            for(int i=0;i<items.size();i++)if(items.get(i).getId().equals(id)){items.remove(i);break;}saveCache();}
        main.post(cb::onSuccess);
    }catch(Exception e){String m=friendly(e);main.post(()->cb.onError(m));}});}
    static String friendly(Exception e){
        if(e instanceof UnknownHostException)return "No internet connection";
        if(e instanceof SocketTimeoutException)return "The server took too long. Try again.";
        if(e instanceof IllegalStateException)return e.getMessage();
        if(e instanceof IOException&&e.getMessage()!=null)return e.getMessage();
        return e.getMessage()==null?"Something went wrong. Try again.":e.getMessage();
    }
    private static void saveCache(){if(prefs==null)return;JSONArray a=new JSONArray();try{for(Item it:items)a.put(it.toJson());}catch(JSONException ignored){}prefs.edit().putString(KEY_CACHE,a.toString()).apply();}
    public static synchronized List<Item> query(String status,String category,String search){return filter(status,category,search,null);}
    /** Returns only reports created by the currently signed-in Firebase user. */
    public static synchronized List<Item> queryMine(String uid,String status){return filter(status,null,null,uid);}
    private static List<Item> filter(String status,String category,String search,String ownerUid){
        String q=search==null?"":search.trim().toLowerCase(Locale.ROOT);List<Item> out=new ArrayList<>();
        for(Item it:items){if(status!=null&&!status.equals(it.getStatus()))continue;if(category!=null&&!category.equals(it.getCategory()))continue;
            if(ownerUid!=null&&!ownerUid.equals(it.getOwnerUid()))continue;
            if(!q.isEmpty()&&!it.getName().toLowerCase(Locale.ROOT).contains(q)&&!it.getLocation().toLowerCase(Locale.ROOT).contains(q)&&!it.getDescription().toLowerCase(Locale.ROOT).contains(q))continue;out.add(it);}
        Collections.sort(out,(a,b)->Long.compare(b.getReportedAt(),a.getReportedAt()));return out;
    }
    /** Counts the reports of one type that are not yet RETURNED. */
    public static int count(String status){int n=0;for(Item it:query(status,null,null))if(!it.isReturned())n++;return n;}
    /** Reports whose id is in the given set (used by "My claims"). */
    public static synchronized List<Item> queryByIds(java.util.Set<String> ids){List<Item> out=new ArrayList<>();
        for(Item it:items)if(ids.contains(it.getId()))out.add(it);
        Collections.sort(out,(a,b)->Long.compare(b.getReportedAt(),a.getReportedAt()));return out;}
    /** Downloads ONE report and replaces it in the saved list (cheap refresh after a claim). Call on a background thread. */
    static void syncOne(String id) throws Exception{
        Item fresh=FirestoreApi.getReport(appContext,id);
        synchronized(ItemRepository.class){for(int i=0;i<items.size();i++)if(items.get(i).getId().equals(id)){items.set(i,fresh);saveCache();return;}
            items.add(fresh);saveCache();}
    }
    public static void refreshOne(String id,Callback cb){io.execute(()->{try{syncOne(id);main.post(cb::onSuccess);}
    catch(Exception e){String m=friendly(e);main.post(()->cb.onError(m));}});}
    public static synchronized Item findById(String id){if(id==null)return null;for(Item it:items)if(it.getId().equals(id))return it;return null;}
}