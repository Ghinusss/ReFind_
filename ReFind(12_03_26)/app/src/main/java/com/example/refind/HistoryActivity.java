package com.example.refind;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.List;

/**
 * Displays only the LOST and FOUND reports created by the current Firebase user.
 * A report with a RED DOT has a new claim waiting for you: tap it to approve or reject.
 */
public class HistoryActivity extends AppCompatActivity {
    private ItemAdapter adapter; private TextView tvEmpty; private SwipeRefreshLayout swipe;
    // Redraws the red dots whenever ClaimRepository gets new data
    private final Runnable claimsListener = this::updateDots;

    @Override protected void onCreate(Bundle b){super.onCreate(b);UiHelper.setupEdgeToEdge(this,true);setContentView(R.layout.activity_item_list);
        UiHelper.setupHeader(this,"My report history");tvEmpty=findViewById(R.id.tvEmpty);
        tvEmpty.setText("You haven't posted any lost or found reports yet.");
        RecyclerView rv=findViewById(R.id.rvItems);UiHelper.padBottomForNavBar(rv);rv.setLayoutManager(new LinearLayoutManager(this));
        adapter=new ItemAdapter(item->startActivity(new Intent(this,ItemDetailActivity.class).putExtra(ItemDetailActivity.EXTRA_ID,item.getId())));rv.setAdapter(adapter);
        swipe=findViewById(R.id.swipeRefresh);swipe.setColorSchemeResources(R.color.brand);swipe.setOnRefreshListener(this::load);
    }
    @Override protected void onStart(){super.onStart();ClaimRepository.addListener(claimsListener);updateDots();}
    @Override protected void onStop(){super.onStop();ClaimRepository.removeListener(claimsListener);}
    @Override protected void onResume(){super.onResume();render();load();ClaimRepository.refresh(null);}
    private void updateDots(){if(adapter!=null)adapter.setUnread(ClaimRepository.unreadReportIds());}
    private void render(){List<Item> mine=ItemRepository.queryMine(Session.getUid(this),null);adapter.submit(mine);tvEmpty.setVisibility(mine.isEmpty()?View.VISIBLE:View.GONE);}
    private void load(){swipe.setRefreshing(true);ItemRepository.refresh(new ItemRepository.Callback(){
        @Override public void onSuccess(){if(isFinishing()||isDestroyed())return;swipe.setRefreshing(false);render();}
        @Override public void onError(String m){if(isFinishing()||isDestroyed())return;swipe.setRefreshing(false);render();Toast.makeText(HistoryActivity.this,"Couldn't refresh history: "+m,Toast.LENGTH_LONG).show();}
    });}
}