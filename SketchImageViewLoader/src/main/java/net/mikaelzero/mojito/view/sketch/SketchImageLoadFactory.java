package net.mikaelzero.mojito.view.sketch;

import android.net.Uri;
import android.view.View;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.gif.GifDrawable;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.request.transition.Transition;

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

            // GIF 改走 Glide 的纯 Java 解码，不再依赖 libpl_droidsonroids_gif.so。
            // SketchImageView 的缩放对任意 Drawable 生效（zoom/Sizes 按 intrinsic 宽高回退计算，
            // 缩放经 setImageMatrix 实现），GifDrawable 自带 Callback 驱动逐帧重绘，
            // 因此全屏看图里 GIF 照常播放且缩放/拖动不受影响。
            if (path != null && isGifFile(path)) {
                Glide.with(view)
                        .asGif()
                        .load(new File(path))
                        // 沿用当前画面（缩略图）做占位，避免切原图时闪烁
                        .placeholder(sketchView.getDrawable())
                        .listener(new RequestListener<GifDrawable>() {
                            @Override
                            public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                        Target<GifDrawable> target, boolean isFirstResource) {
                                // 解码失败回退 Sketch 静态解码，至少显示画面
                                displayBySketch(sketchView, path);
                                return true;
                            }

                            @Override
                            public boolean onResourceReady(GifDrawable resource, Object model,
                                                           Target<GifDrawable> target,
                                                           Transition<? super GifDrawable> transition,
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
            return view.getDrawable(); // 解决缩略图切换到原图显示的时候会闪烁的问题
        }).commit();
    }

    /** 读文件头 6 字节判断 GIF87a / GIF89a */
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
