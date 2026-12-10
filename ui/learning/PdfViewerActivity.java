package td.teladoum.baobab.ui.learning;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

import es.dmoral.toasty.Toasty;
import td.teladoum.baobab.R;

/**
 * Activité de lecture PDF intégrée utilisant l'API native PdfRenderer d'Android.
 * Supporte le zoom (pincement, double tap) et le mode plein écran (full screen).
 */
public class PdfViewerActivity extends AppCompatActivity {

    private PdfRenderer pdfRenderer;
    private ParcelFileDescriptor parcelFileDescriptor;
    private RecyclerView rvPdfPages;
    private TextView tvPageInfo;
    private PdfPageAdapter pageAdapter;
    private Toolbar toolbarPdf;
    private boolean isFullscreen = false;
    private Menu menu;
    private String currentPath;
    private Uri pdfUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        //   androidx.activity.EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_viewer);

        td.teladoum.baobab.utils.WindowUtils.setupEdgeToEdge(this);

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(true);
            controller.setAppearanceLightNavigationBars(true);
        }

        toolbarPdf = findViewById(R.id.toolbarPdf);
        setSupportActionBar(toolbarPdf);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Lecteur PDF 📖");
        }

        rvPdfPages = findViewById(R.id.rvPdfPages);
        tvPageInfo = findViewById(R.id.tvPageInfo);
        rvPdfPages.setLayoutManager(new LinearLayoutManager(this));

        String pdfUrlOrPath = getIntent().getStringExtra("pdf_path");
        String title = getIntent().getStringExtra("pdf_title");
        if (title != null && !title.isEmpty() && getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }

        openRenderer(pdfUrlOrPath);
    }

    private void openRenderer(String path) {
        currentPath = path;
        try {
            File file = null;
            if (path != null && path.startsWith("content://")) {
                pdfUri = Uri.parse(path);
                try {
                    getContentResolver().takePersistableUriPermission(pdfUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}

                try {
                    file = File.createTempFile("temp_book", ".pdf", getCacheDir());
                    try (InputStream rawInputStream = getContentResolver().openInputStream(pdfUri);
                         BufferedInputStream inputStream = new BufferedInputStream(rawInputStream);
                         FileOutputStream outputStream = new FileOutputStream(file)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = inputStream.read(buffer)) != -1) {
                            outputStream.write(buffer, 0, read);
                        }
                    }
                } catch (SecurityException se) {
                    openWithExternalApp(pdfUri);
                    finish();
                    return;
                }
            } else if (path != null && new File(path).exists()) {
                file = new File(path);
                pdfUri = Uri.fromFile(file);
            } else {
                if (path != null && (path.startsWith("http://") || path.startsWith("https://"))) {
                    pdfUri = Uri.parse(path);
                }
                file = File.createTempFile("sample_book", ".pdf", getCacheDir());
            }

            if (file != null && file.exists()) {
                parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            } else if (pdfUri != null) {
                parcelFileDescriptor = getContentResolver().openFileDescriptor(pdfUri, "r");
            }

            if (parcelFileDescriptor != null) {
                pdfRenderer = new PdfRenderer(parcelFileDescriptor);
                pageAdapter = new PdfPageAdapter();
                rvPdfPages.setAdapter(pageAdapter);

                tvPageInfo.setText(getString(R.string.total_pages_format, pdfRenderer.getPageCount()));
            }
        } catch (Exception e) {
            if (pdfUri != null) {
                openWithExternalApp(pdfUri);
            } else {
                Toasty.error(this, R.string.toast_cannot_open_document, Toasty.LENGTH_SHORT).show();
            }
            finish();
        }
    }

    private void openWithExternalApp(Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("PDF", uri));
            try {
                grantUriPermission(getPackageName(), uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            startActivity(Intent.createChooser(intent, getString(R.string.chooser_open_pdf_with)));
        } catch (Exception e) {
            Toasty.error(this, R.string.toast_no_external_pdf_app, Toasty.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        this.menu = menu;
        getMenuInflater().inflate(R.menu.pdf_viewer_menu, menu);
        updateFullscreenMenuIcon();
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.action_open_external) {
            if (pdfUri != null) {
                openWithExternalApp(pdfUri);
            } else if (currentPath != null) {
                Uri uri = currentPath.startsWith("content://") || currentPath.startsWith("file://") || currentPath.startsWith("http")
                        ? Uri.parse(currentPath)
                        : Uri.fromFile(new File(currentPath));
                openWithExternalApp(uri);
            } else {
                Toasty.error(this, R.string.toast_invalid_pdf_document, Toasty.LENGTH_SHORT).show();
            }
            return true;
        } else if (item.getItemId() == R.id.action_fullscreen) {
            toggleFullscreen();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void toggleFullscreen() {
        isFullscreen = !isFullscreen;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());

        if (isFullscreen) {
            if (getSupportActionBar() != null) {
                getSupportActionBar().hide();
            }
            if (toolbarPdf != null) {
                toolbarPdf.setVisibility(View.GONE);
            }
            tvPageInfo.setVisibility(View.GONE);
            if (controller != null) {
                controller.hide(WindowInsetsCompat.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            if (getSupportActionBar() != null) {
                getSupportActionBar().show();
            }
            if (toolbarPdf != null) {
                toolbarPdf.setVisibility(View.VISIBLE);
            }
            tvPageInfo.setVisibility(View.VISIBLE);
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars());
            }
        }
        updateFullscreenMenuIcon();
    }

    private void updateFullscreenMenuIcon() {
        if (menu != null) {
            MenuItem item = menu.findItem(R.id.action_fullscreen);
            if (item != null) {
                item.setTitle(isFullscreen ? R.string.menu_exit_fullscreen : R.string.menu_fullscreen);
            }
        }
    }

    private class PdfPageAdapter extends RecyclerView.Adapter<PdfPageAdapter.PageViewHolder> {

        @NonNull
        @Override
        public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pdf_page, parent, false);
            return new PageViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
            try {
                PdfRenderer.Page page = pdfRenderer.openPage(position);
                int pageWidth = page.getWidth();
                int pageHeight = page.getHeight();

                int scale = 3; // Render at 3x resolution for ultra sharpness and clarity
                int screenWidth = getResources().getDisplayMetrics().widthPixels - 32;
                int bitmapWidth = screenWidth * scale;
                int bitmapHeight = (int) (bitmapWidth * ((float) pageHeight / pageWidth));

                Bitmap bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                page.close();

                // Définition explicite des dimensions de la vue pour garantir la visibilité immédiate de la page
                int viewHeight = (int) (screenWidth * ((float) pageHeight / pageWidth));
                ViewGroup.LayoutParams params = holder.imgPdfPage.getLayoutParams();
                params.width = screenWidth;
                params.height = viewHeight;
                holder.imgPdfPage.setLayoutParams(params);

                android.graphics.drawable.BitmapDrawable drawable = new android.graphics.drawable.BitmapDrawable(getResources(), bitmap);
                drawable.setFilterBitmap(true); // Active le filtrage bilinéaire pour éliminer tout flou lors du zoom
                holder.imgPdfPage.setImageDrawable(drawable);
                holder.imgPdfPage.fitImageToView();

                // Un simple clic sur une page PDF bascule également le mode plein écran pour un confort optimal
                holder.imgPdfPage.setOnClickListener(v -> toggleFullscreen());
            } catch (Exception e) {
                // Ignored
            }
        }

        @Override
        public int getItemCount() {
            return pdfRenderer != null ? pdfRenderer.getPageCount() : 0;
        }

        public class PageViewHolder extends RecyclerView.ViewHolder {
            ZoomImageView imgPdfPage;

            public PageViewHolder(@NonNull View itemView) {
                super(itemView);
                imgPdfPage = itemView.findViewById(R.id.imgPdfPage);
            }
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (pdfRenderer != null) pdfRenderer.close();
            if (parcelFileDescriptor != null) parcelFileDescriptor.close();
        } catch (Exception ignored) {}
        super.onDestroy();
    }
}
