package net.mikaelzero.mojito.view.sketch;

import android.net.Uri;
import android.view.View;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.gif.GifDrawable;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

import net.mikaelzero.mojito.interfaces.ImageViewLoadFactory;
import net.mikaelzero.mojito.loader.ContentLoader;
import net.mikaelzero.mojito.view.sketch.core.Sketch;
import net.mikaelzero.mojito.view.sketch.core.SketchImageView;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;


public class SketchImageLoadFactory implements ImageViewLoadFactory {
    @Override
    public void loadSillContent(@NotNull View view, @NotNull Uri uri) {
        if (view instanceof SketchImageView) {
            SketchImageView sketchView = (SketchImageView) view;
            String path = uri.getPath();

            if (path != null && isGifFile(path)) {
                Glide.with(view)
                        .asGif()
                        .load(new File(path))
                        .placeholder(sketchView.getDrawable())
                        .listener(new RequestListener<GifDrawable>() {
                            @Override
                            public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                        Target<GifDrawable> target, boolean isFirstResource) {
                                displayBySketch(sketchView, path);
                                return true;
                            }

                            @Override
                            public boolean onResourceReady(GifDrawable resource, Object model,
                                                           Target<GifDrawable> target,
                                                           DataSource dataSource,
                                                           boolean isFirstResource) {
                                return false;
                            }
                        })
                        .into(sketchView);
                return;
            }

            displayBySketch(sketchView, path);
        }
    }

    private void displayBySketch(@NotNull SketchImageView view, String path) {
        Sketch.with(view.getContext()).display(path, view).loadingImage((context, sketchView, displayOptions) -> {
            return view.getDrawable();
        }).commit();
    }

    private static boolean isGifFile(@NotNull String path) {
        try (InputStream is = new FileInputStream(path)) {
            byte[] header = new byte[6];
            if (is.read(header) != 6) return false;
            return header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                    && header[3] == '8' && (header[4] == '7' || header[4] == '9')
                    && header[5] == 'a';
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void loadContentFail(@NotNull View view, int drawableResId) {
        if (view instanceof SketchImageView) {
            ((SketchImageView) view).displayResourceImage(drawableResId);
        }
    }

    @NotNull
    @Override
    public ContentLoader newContentLoader() {
        return new SketchContentLoaderImpl();
    }
}
