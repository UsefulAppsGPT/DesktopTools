import cz.desktoptools.pocket.TransferBatch;
public class TransferBatchTest {
    static int n;
    static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
    public static void main(String[] args){
        TransferBatch b=new TransferBatch();
        check(b.add(4_310_000_000L));check(b.add(45_690_000_000L));check(b.knownBytes()==50_000_000_000L);check(!b.add(1));check(b.knownBytes()==50_000_000_000L);
        check(b.add(-1));check(b.unknownCount()==1);check(!b.add(Long.MAX_VALUE));
        TransferBatch c=new TransferBatch();check(!c.add(50_000_000_001L));check(c.knownBytes()==0);check(c.add(0));check(c.add(-1));check(c.unknownCount()==1);
        System.out.println(n+" batch size checks passed");
    }
}
