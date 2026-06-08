package com.jieqi.domain;

public final class Piece {
    public final Color color;
    public final PieceType coverType;
    public PieceType realType;
    public boolean visible;

    public Piece(Color color, PieceType coverType, PieceType realType, boolean visible) {
        this.color = color;
        this.coverType = coverType;
        this.realType = realType;
        this.visible = visible;
    }

    public PieceType movingType() {
        return visible ? realType : coverType;
    }

    public Piece copyPublic() {
        return new Piece(color, coverType, visible ? realType : null, visible);
    }
}
