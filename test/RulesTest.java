import cycle.Rules;
public class RulesTest {
    public static void main(String[] args) {
        for(int days:new int[]{1,7,365}) {
            long span=days*24000L;
            for(int i=0;i<64;i++) assert Rules.phase(span*i/16,days,"auto")==i;
            assert Rules.phase(span*4,days,"auto")==0;
            assert Rules.phase(-1,days,"auto")==63;
        }
        assert Rules.phase(0,7,"winter")==28;
        assert Rules.color(6,160,false,123)!=123;
        assert Rules.color(6,63,false,123)==123;
        assert Rules.color(63,64,true,123)==0xd4b453;
        assert Rules.color(-1,64,true,123)==123;
        assert Rules.slide(64,5,64,3);
        assert !Rules.slide(64,4,64,3);
        assert Rules.slide(65,2,64,8);
        assert !Rules.slide(65,1,64,8);
        System.out.println("Calendar, tints and slide thresholds passed");
    }
}
