package com.instagram.model.mediasize;

import com.instagram.common.typedurl.ImageUrl;

public final class ExtendedImageUrl implements ImageUrl {
    public Integer A03;
    public Integer A04;
    public String A0B;

    @Override
    public String getUrl() {
        return A0B;
    }
}
