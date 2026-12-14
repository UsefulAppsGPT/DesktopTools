package cz.desktoptools.pocket;

/** Size checks for local file handoff. Unknown file sizes are not assumed to be zero for verification. */
public final class TransferBatch {
    public static final long LIMIT_BYTES=50_000_000_000L;
    private long knownBytes;
    private int unknown;
    public boolean add(long size){
        if(size<0){unknown++;return true;}
        if(size>LIMIT_BYTES-knownBytes)return false;
        knownBytes+=size;return true;
    }
    public long knownBytes(){return knownBytes;}
    public int unknownCount(){return unknown;}
}
