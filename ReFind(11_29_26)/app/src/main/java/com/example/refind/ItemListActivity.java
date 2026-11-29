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

/** "Lost items", "Found items" or "All reports", depending on EXTRA_STATUS. */
public class ItemListActivity extends AppCompatActivity {

    public static final String EXTRA_STATUS = "status"; // Item.LOST, Item.FOUND, or none for all

    private String status;
    private ItemAdapter adapter;
    private TextView tvEmpty;
    private SwipeRefreshLayout swipeRefresh;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiHelper.setupEdgeToEdge(this, true);
        setContentView(R.layout.activity_item_list);

        String extra = getIntent().getStringExtra(EXTRA_STATUS);
        status = Item.LOST.equals(extra) ? Item.LOST : Item.FOUND.equals(extra) ? Item.FOUND : null;

        String title = Item.LOST.equals(status) ? "Lost items"
                : Item.FOUND.equals(status) ? "Found items"
                : "All reports";
        UiHelper.setupHeader(this, title);

        tvEmpty = findViewById(R.id.tvEmpty);
        tvEmpty.setText(Item.LOST.equals(status) ? "No lost items reported yet."
                : Item.FOUND.equals(status) ? "No found items reported yet."
                : "No reports yet.");

        RecyclerView rv = findViewById(R.id.rvItems);
        UiHelper.padBottomForNavBar(rv);
        rv.setLayoutManager(new LinearLayoutManager(this));
        // INTENT (explicit + extra): tapping a row opens ItemDetailActivity for that item
        adapter = new ItemAdapter(item -> startActivity(
                new Intent(this, ItemDetailActivity.class)
                        .putExtra(ItemDetailActivity.EXTRA_ID, item.getId())));
        rv.setAdapter(adapter);

        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setColorSchemeResources(R.color.brand);
        swipeRefresh.setOnRefreshListener(this::loadFromServer);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
        loadFromServer();
    }

    private void render() {
        List<Item> list = ItemRepository.query(status, null, null);
        adapter.submit(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** API CALL (Firebase Firestore, GET): downloads the latest reports. */
    private void loadFromServer() {
        swipeRefresh.setRefreshing(true);
        ItemRepository.refresh(new ItemRepository.Callback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                swipeRefresh.setRefreshing(false);
                render();
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) return;
                swipeRefresh.setRefreshing(false);
                // TOAST: tells the user the reports couldn't be downloaded
                Toast.makeText(ItemListActivity.this, "Couldn't load reports: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }
}
