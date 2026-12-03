package com.example.refind;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.MenuItem;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;

import java.util.List;

/** Home screen: search, categories, recent reports, side menu (log out + dark mode). */
public class HomeActivity extends AppCompatActivity {

    private static final int RECENT_LIMIT = 5;

    private DrawerLayout drawer;
    private SwipeRefreshLayout swipeRefresh;
    private ItemAdapter adapter;
    private EditText etSearch;
    private TextView tvLostCount, tvFoundCount, tvEmpty;
    private String selectedCategory = null; // null = "All"
    private View dotMenu;                    // red dot on the burger button

    // Redraws the red dots whenever ClaimRepository gets new data
    private final Runnable claimsListener = this::updateDots;

    // Android 13+ asks the user before an app may show notifications
    private final ActivityResultLauncher<String> askNotificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Safety: if nobody is logged in, go back to the login screen
        if (!Session.isLoggedIn(this)) {
            openLogin();
            return;
        }

        UiHelper.setupEdgeToEdge(this, true);
        setContentView(R.layout.activity_home);
        UiHelper.padTopForStatusBar(findViewById(R.id.header));

        String ucId = Session.getUcId(this);
        ((TextView) findViewById(R.id.tvUcId)).setText("UC ID " + ucId + "  •  " + Session.getEmail(this));

        drawer = findViewById(R.id.drawerLayout);
        etSearch = findViewById(R.id.etSearch);
        tvLostCount = findViewById(R.id.tvLostCount);
        tvFoundCount = findViewById(R.id.tvFoundCount);
        tvEmpty = findViewById(R.id.tvEmpty);

        dotMenu = findViewById(R.id.dotMenu);
        setupDrawer(ucId);
        askForNotificationPermission();

        // Buttons and cards
        findViewById(R.id.btnMenu).setOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
        findViewById(R.id.btnReportLost).setOnClickListener(v -> openReport(Item.LOST));
        findViewById(R.id.btnReportFound).setOnClickListener(v -> openReport(Item.FOUND));
        findViewById(R.id.cardLostCount).setOnClickListener(v -> openList(Item.LOST));
        findViewById(R.id.cardFoundCount).setOnClickListener(v -> openList(Item.FOUND));
        findViewById(R.id.tvSeeAll).setOnClickListener(v -> openList(null));

        // Recent reports list
        RecyclerView rv = findViewById(R.id.rvRecent);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ItemAdapter(this::openDetail);
        rv.setAdapter(adapter);

        setupCategoryChips();

        // Pull down to download the latest reports from Firebase
        swipeRefresh = findViewById(R.id.swipeRefresh);
        swipeRefresh.setColorSchemeResources(R.color.brand);
        swipeRefresh.setOnRefreshListener(this::loadFromServer);

        // Live search
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { render(); }
            @Override public void afterTextChanged(Editable s) { }
        });

        // Bottom navigation: Lost / Found open their lists; Home stays selected
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setSelectedItemId(R.id.nav_home);
        bottomNav.setOnItemSelectedListener(menuItem -> {
            int id = menuItem.getItemId();
            if (id == R.id.nav_lost) { openList(Item.LOST); return false; }
            if (id == R.id.nav_found) { openList(Item.FOUND); return false; }
            return true;
        });

        // Back button closes the side menu first
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter == null) return;
        render();          // show the saved copy right away
        loadFromServer();  // then get the latest reports from Firebase
        ClaimRepository.refresh(null);  // and check for new claims (red dots + notification)
    }

    @Override
    protected void onStart() {
        super.onStart();
        ClaimRepository.addListener(claimsListener);
        updateDots();
    }

    @Override
    protected void onStop() {
        super.onStop();
        ClaimRepository.removeListener(claimsListener);
    }

    private void askForNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            askNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    /** RED DOTS: burger menu = anything new, "My report history" = someone claimed my report,
     *  "My claims" = a decision on my claim, and the report rows in the list. */
    private void updateDots() {
        if (adapter == null) return;
        dotMenu.setVisibility(ClaimRepository.hasUnreadAny() ? View.VISIBLE : View.GONE);
        NavigationView nav = findViewById(R.id.navView);
        setDot(nav, R.id.drawer_history, ClaimRepository.hasUnreadPoster());
        setDot(nav, R.id.drawer_claims, ClaimRepository.hasUnreadClaimant());
        adapter.setUnread(ClaimRepository.unreadReportIds());
    }

    private void setDot(NavigationView nav, int menuId, boolean show) {
        MenuItem item = nav.getMenu().findItem(menuId);
        View dot = item == null ? null : item.getActionView();
        if (dot != null) dot.setVisibility(show ? View.VISIBLE : View.GONE);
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
                render();
                // TOAST: tells the user the reports couldn't be downloaded
                Toast.makeText(HomeActivity.this, "Couldn't load reports: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    // ===== Side menu (hamburger) =====
    private void setupDrawer(String ucId) {
        NavigationView nav = findViewById(R.id.navView);
        View header = nav.getHeaderView(0);
        ((TextView) header.findViewById(R.id.tvNavUcId)).setText("UC ID " + ucId);

        MenuItem darkItem = nav.getMenu().findItem(R.id.drawer_dark);
        View switchView = darkItem.getActionView();
        if (switchView instanceof CompoundButton) {
            ((CompoundButton) switchView).setChecked(Session.isDarkMode(this));
        }

        nav.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.drawer_lost) {
                closeDrawer();
                openList(Item.LOST);
            } else if (id == R.id.drawer_found) {
                closeDrawer();
                openList(Item.FOUND);
            } else if (id == R.id.drawer_all) {
                closeDrawer();
                openList(null);
            } else if (id == R.id.drawer_history) {
                closeDrawer();
                startActivity(new Intent(this, HistoryActivity.class));
            } else if (id == R.id.drawer_claims) {
                closeDrawer();
                // INTENT (explicit + extra): the list of reports I have claimed
                startActivity(new Intent(this, ItemListActivity.class)
                        .putExtra(ItemListActivity.EXTRA_CLAIMS, true));
            } else if (id == R.id.drawer_dark) {
                toggleDarkMode(switchView);
            } else if (id == R.id.drawer_logout) {
                closeDrawer();
                confirmLogout();
            }
            return false; // don't leave the item highlighted
        });
    }

    private void closeDrawer() {
        drawer.closeDrawer(GravityCompat.START);
    }

    /** Switches between Light (white) and Dark (matte black). The screen redraws itself. */
    private void toggleDarkMode(View switchView) {
        boolean dark = !Session.isDarkMode(this);
        Session.setDarkMode(this, dark);
        if (switchView instanceof CompoundButton) ((CompoundButton) switchView).setChecked(dark);
        AppCompatDelegate.setDefaultNightMode(dark
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    // ===== Categories =====
    private void setupCategoryChips() {
        ChipGroup group = findViewById(R.id.chipGroupCategories);
        addChip(group, "All", null, true);
        for (String category : ItemRepository.CATEGORIES) {
            addChip(group, category, category, false);
        }
        group.setOnCheckedStateChangeListener((g, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            Chip chip = g.findViewById(checkedIds.get(0));
            selectedCategory = chip == null ? null : (String) chip.getTag();
            render();
        });
    }

    private void addChip(ChipGroup group, String label, String category, boolean checked) {
        Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_category_chip, group, false);
        chip.setId(View.generateViewId());
        chip.setText(label);
        chip.setTag(category);
        group.addView(chip);
        chip.setChecked(checked);
    }

    // ===== List + counters =====
    private void render() {
        String query = etSearch.getText().toString();
        List<Item> list = ItemRepository.query(null, selectedCategory, query);

        boolean filtering = selectedCategory != null || !query.trim().isEmpty();
        if (!filtering && list.size() > RECENT_LIMIT) {
            list = list.subList(0, RECENT_LIMIT);
        }
        adapter.submit(list);

        int lost = ItemRepository.count(Item.LOST);
        int found = ItemRepository.count(Item.FOUND);
        tvLostCount.setText(String.valueOf(lost));
        tvFoundCount.setText(String.valueOf(found));

        if (list.isEmpty()) {
            tvEmpty.setText(lost + found == 0
                    ? "No reports yet. Tap Report lost or Report found to add one."
                    : "No reports match your search.");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }
    }

    // ===== Intents =====

    // INTENT (explicit + extra): opens ReportActivity; the extra tells it LOST or FOUND
    private void openReport(String mode) {
        startActivity(new Intent(this, ReportActivity.class)
                .putExtra(ReportActivity.EXTRA_MODE, mode));
    }

    // INTENT (explicit + extra): opens ItemListActivity showing Lost, Found, or All items
    private void openList(String status) {
        Intent i = new Intent(this, ItemListActivity.class);
        if (status != null) i.putExtra(ItemListActivity.EXTRA_STATUS, status);
        startActivity(i);
    }

    // INTENT (explicit + extra): opens ItemDetailActivity for the tapped item (sends its ID)
    private void openDetail(Item item) {
        startActivity(new Intent(this, ItemDetailActivity.class)
                .putExtra(ItemDetailActivity.EXTRA_ID, item.getId()));
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Log out?")
                .setMessage("You will need your university email and password to log back in.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out", (d, w) -> {
                    Session.logout(this);
                    ClaimRepository.clear();
                    // TOAST: confirms the user has logged out
                    Toast.makeText(this, "You have been logged out", Toast.LENGTH_SHORT).show();
                    openLogin();
                })
                .show();
    }

    // INTENT (explicit + flags): go back to the login screen and clear all previous screens
    private void openLogin() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}