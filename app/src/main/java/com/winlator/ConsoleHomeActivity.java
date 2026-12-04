package com.winlator;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.winlator.container.ContainerManager;
import com.winlator.container.Shortcut;
import com.winlator.core.AppUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ConsoleHomeActivity extends AppCompatActivity {
    private static final int PICK_POSTER = 4101;
    private static final int PICK_BANNER = 4102;

    private final Handler handler = new Handler();
    private final List<Shortcut> games = new ArrayList<>();
    private RecyclerView gameShelf;
    private GameAdapter gameAdapter;
    private TextView heroTitle;
    private TextView heroBadges;
    private ImageView heroWallpaper;
    private TextView clockStatus;
    private TextView batteryStatus;
    private TextView networkStatus;
    private SharedPreferences artPreferences;
    private int selectedPosition = 0;
    private int pendingImageType;

    private final Runnable clockUpdate = new Runnable() {
        @Override
        public void run() {
            clockStatus.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
            updateBatteryAndNetwork();
            handler.postDelayed(this, 30000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_console_home);
        AppUtils.hideSystemUI(this);
        artPreferences = getSharedPreferences("alp_console_art", Context.MODE_PRIVATE);

        heroTitle = findViewById(R.id.HeroTitle);
        heroBadges = findViewById(R.id.HeroBadges);
        heroWallpaper = findViewById(R.id.HeroWallpaper);
        clockStatus = findViewById(R.id.ClockStatus);
        batteryStatus = findViewById(R.id.BatteryStatus);
        networkStatus = findViewById(R.id.NetworkStatus);
        gameShelf = findViewById(R.id.GameShelf);

        loadGames();
        gameAdapter = new GameAdapter();
        LinearLayoutManager layoutManager = new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false);
        gameShelf.setLayoutManager(layoutManager);
        gameShelf.setAdapter(gameAdapter);
        gameShelf.setOnKeyListener((view, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                    keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
                    return moveSelection(1);
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                    keyCode == KeyEvent.KEYCODE_BUTTON_L1) {
                    return moveSelection(-1);
                }
            }
            return false;
        });

        findViewById(R.id.PlayButton).setOnClickListener(view -> playSelected());
        findViewById(R.id.GameOptionsButton).setOnClickListener(view -> showGameOptions());
        findViewById(R.id.SettingsGear).setOnClickListener(view -> openClassicManager(R.id.menu_item_settings));

        findViewById(R.id.TabGames).setOnClickListener(view -> selectTab(0));
        findViewById(R.id.TabContainers).setOnClickListener(view -> openClassicManager(R.id.menu_item_containers));
        findViewById(R.id.TabDrivers).setOnClickListener(view -> openClassicManager(R.id.menu_item_settings));
        findViewById(R.id.TabSettings).setOnClickListener(view -> openClassicManager(R.id.menu_item_settings));

        if (!games.isEmpty()) selectGame(0);
        handler.post(clockUpdate);
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppUtils.hideSystemUI(this);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void loadGames() {
        games.clear();
        games.addAll(new ContainerManager(this).loadShortcuts(null));
    }

    private void selectTab(int tabIndex) {
        if (tabIndex == 0) {
            gameShelf.requestFocus();
            return;
        }
        openClassicManager(tabIndex == 1 ? R.id.menu_item_containers : R.id.menu_item_settings);
    }

    private void openClassicManager(int menuItemId) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("selected_menu_item_id", menuItemId);
        startActivity(intent);
    }

    private void updateBatteryAndNetwork() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) {
                batteryStatus.setText((level * 100 / scale)+"%");
            }
        }

        ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        boolean connected = false;
        if (cm != null) {
            Network network = cm.getActiveNetwork();
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            if (caps != null) {
                connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) networkStatus.setText("Wi-Fi");
                else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) networkStatus.setText("5G");
                else networkStatus.setText("Online");
            }
        }
        if (!connected) networkStatus.setText("Offline");
    }

    private boolean moveSelection(int delta) {
        int maxPosition = games.size();
        int next = Math.max(0, Math.min(maxPosition, selectedPosition + delta));
        if (next == selectedPosition) return false;
        selectGame(next);
        gameShelf.smoothScrollToPosition(next);
        return true;
    }

    private Shortcut getSelectedShortcut() {
        if (selectedPosition < 0 || selectedPosition >= games.size()) return null;
        return games.get(selectedPosition);
    }

    private void selectGame(int position) {
        if (position < 0 || position > games.size()) return;
        int previous = selectedPosition;
        selectedPosition = position;
        if (gameAdapter != null) {
            gameAdapter.notifyItemChanged(previous);
            gameAdapter.notifyItemChanged(position);
        }

        if (position >= games.size()) {
            heroTitle.setText("Add Game");
            heroBadges.setText("Direct .exe shortcuts  •  Container aware");
            heroWallpaper.setImageDrawable(null);
            return;
        }

        Shortcut shortcut = games.get(position);
        heroTitle.setText(shortcut.name);
        heroBadges.setText("Turnip Adreno 650  •  DXVK 2.4.1  •  Direct Launch");
        String bannerPath = artPreferences.getString(artKey(shortcut, "banner"), null);
        if (bannerPath != null) {
            Bitmap banner = decodeBitmap(new File(bannerPath), 1600, 900);
            if (banner != null) {
                heroWallpaper.animate().alpha(0.35f).setDuration(90).withEndAction(() -> {
                    heroWallpaper.setImageBitmap(banner);
                    heroWallpaper.animate().alpha(1.0f).setDuration(180).start();
                }).start();
            }
        }
        else heroWallpaper.setImageResource(R.drawable.alp_boot_background);
    }

    private void playSelected() {
        if (selectedPosition >= games.size()) {
            openClassicManager(R.id.menu_item_shortcuts);
            return;
        }
        Shortcut shortcut = getSelectedShortcut();
        if (shortcut != null) launchShortcut(shortcut, false);
    }

    private void launchShortcut(Shortcut shortcut, boolean openDesktop) {
        View overlay = findViewById(R.id.LaunchOverlay);
        TextView launchTitle = findViewById(R.id.LaunchTitle);
        launchTitle.setText(openDesktop ? "Opening Windows Desktop..." : "Launching "+shortcut.name+"...");
        overlay.setVisibility(View.VISIBLE);

        heroWallpaper.setImageDrawable(null);
        gameShelf.setAdapter(null);
        System.gc();

        handler.postDelayed(() -> {
            Intent intent = new Intent(this, XServerDisplayActivity.class);
            intent.putExtra("container_id", shortcut.container.id);
            if (!openDesktop) intent.putExtra("shortcut_path", shortcut.file.getPath());
            startActivity(intent);
            finish();
        }, 500L);
    }

    private void showGameOptions() {
        Shortcut shortcut = getSelectedShortcut();
        if (shortcut == null) {
            openClassicManager(R.id.menu_item_shortcuts);
            return;
        }

        CharSequence[] items = {
            "Pick Card Poster",
            "Pick Hero Banner",
            "Edit Shortcut Settings",
            "Open Windows Desktop (Explorer)"
        };
        new AlertDialog.Builder(this)
            .setTitle(shortcut.name)
            .setItems(items, (dialog, which) -> {
                if (which == 0) pickImage(PICK_POSTER, shortcut);
                else if (which == 1) pickImage(PICK_BANNER, shortcut);
                else if (which == 2) openClassicManager(R.id.menu_item_shortcuts);
                else launchShortcut(shortcut, true);
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void pickImage(int requestType, Shortcut shortcut) {
        pendingImageType = requestType;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, requestType);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;

        Shortcut shortcut = getSelectedShortcut();
        if (shortcut == null) return;
        Uri uri = data.getData();
        String kind = requestCode == PICK_POSTER ? "poster" : "banner";
        File file = copyPickedImage(uri, kind+"_"+Math.abs(shortcut.file.getPath().hashCode()));
        if (file != null) {
            artPreferences.edit().putString(artKey(shortcut, kind), file.getAbsolutePath()).apply();
            if (kind.equals("banner")) selectGame(selectedPosition);
            else gameAdapter.notifyItemChanged(selectedPosition);
        }
    }

    private File copyPickedImage(Uri uri, String fileName) {
        File dir = new File(getFilesDir(), "alp_console_art");
        if (!dir.exists() && !dir.mkdirs()) {
            AppUtils.showToast(this, R.string.unable_to_import_game_art);
            return null;
        }
        File output = new File(dir, fileName+".png");
        try (InputStream input = getContentResolver().openInputStream(uri);
             FileOutputStream stream = new FileOutputStream(output)) {
            if (input == null) {
                AppUtils.showToast(this, R.string.unable_to_import_game_art);
                return null;
            }
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) stream.write(buffer, 0, count);
            return output;
        }
        catch (IOException e) {
            output.delete();
            AppUtils.showToast(this, R.string.unable_to_import_game_art);
            return null;
        }
    }

    private String artKey(Shortcut shortcut, String kind) {
        return kind+"_"+shortcut.file.getPath();
    }

    private Bitmap decodeBitmap(File file, int maxWidth, int maxHeight) {
        if (!file.isFile()) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int sample = 1;
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event);
        int keyCode = event.getKeyCode();
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) return moveSelection(-1) || super.dispatchKeyEvent(event);
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) return moveSelection(1) || super.dispatchKeyEvent(event);
        if (keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_BUTTON_A) {
            playSelected();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_ESCAPE ||
            keyCode == KeyEvent.KEYCODE_BACK ||
            keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            moveTaskToBack(true);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_L1) {
            openClassicManager(R.id.menu_item_containers);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
            openClassicManager(R.id.menu_item_settings);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_Y) {
            showGameOptions();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private class GameAdapter extends RecyclerView.Adapter<GameAdapter.ViewHolder> {
        private class ViewHolder extends RecyclerView.ViewHolder {
            final View root;
            final ImageView poster;
            final TextView title;
            final TextView addLabel;

            ViewHolder(View view) {
                super(view);
                root = view;
                poster = view.findViewById(R.id.GamePoster);
                title = view.findViewById(R.id.GameTitle);
                addLabel = view.findViewById(R.id.AddGameLabel);
            }
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = getLayoutInflater().inflate(R.layout.item_console_game, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.itemView.setOnClickListener(view -> {
                selectGame(position);
                if (position >= games.size()) openClassicManager(R.id.menu_item_shortcuts);
                else gameShelf.smoothScrollToPosition(position);
            });
            holder.itemView.setOnFocusChangeListener((view, focused) -> {
                if (focused) selectGame(position);
            });

            holder.root.setBackgroundResource(position == selectedPosition
                ? R.drawable.console_card_focused : R.drawable.console_card_glass);
            holder.root.animate().cancel();
            holder.root.animate()
                .scaleX(position == selectedPosition ? 1.12f : 1.0f)
                .scaleY(position == selectedPosition ? 1.12f : 1.0f)
                .translationY(position == selectedPosition ? -8f : 0f)
                .setDuration(160L)
                .start();

            if (position >= games.size()) {
                holder.poster.setVisibility(View.GONE);
                holder.title.setVisibility(View.GONE);
                holder.addLabel.setVisibility(View.VISIBLE);
            }
            else {
                holder.poster.setVisibility(View.VISIBLE);
                holder.title.setVisibility(View.VISIBLE);
                holder.addLabel.setVisibility(View.GONE);
                Shortcut shortcut = games.get(position);
                holder.title.setText(shortcut.name);
                String posterPath = artPreferences.getString(artKey(shortcut, "poster"), null);
                if (posterPath != null) {
                    Bitmap poster = decodeBitmap(new File(posterPath), 360, 360);
                    if (poster != null) holder.poster.setImageBitmap(poster);
                    else if (shortcut.icon != null) holder.poster.setImageBitmap(shortcut.icon);
                    else holder.poster.setImageResource(R.drawable.container_file_link);
                }
                else if (shortcut.icon != null) holder.poster.setImageBitmap(shortcut.icon);
                else holder.poster.setImageResource(R.drawable.container_file_link);
            }
        }

        @Override
        public int getItemCount() {
            return games.size() + 1;
        }
    }
}
