package com.mdovideo.rifornimento;
public class ReceiptParserTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        ReceiptParser.Result r=ReceiptParser.parse("Distributore: Eni\nBenzina\n10,000 L\nPrezzo unitario 1,800\nTotale 18,00 EUR\nIVA 3,25\n03/12/2025\nContachilometri: 83628");
        check(!r.conflict&&r.fuel==0&&r.total==18&&r.quantity==10&&r.price==1.8&&r.odometer==83628&&r.date>0&&r.station.equals("Eni"),"petrol");
        r=ReceiptParser.parse("METANO\nQuantità 8,000 kg\n1,500 €/kg\nImporto totale 12,00");
        check(!r.conflict&&r.fuel==3&&r.quantity==8&&r.price==1.5&&r.total==12,"cng");
        check(ReceiptParser.parse("Totale 18,00\nTotale 20,00").conflict,"duplicate totals");
        check(ReceiptParser.parse("Diesel\n10,000 L\nPrezzo unitario 2,000\nTotale 30,00").conflict,"math mismatch");
        check(ReceiptParser.parse("Metano\n10,000 L\nTotale 20,00").conflict,"wrong unit");
        check(Double.isNaN(ReceiptParser.parse("IVA 3,00\nRESTO 8,00").total),"tax/change");
        check(Double.isNaN(ReceiptParser.parse("foto illeggibile").total),"empty fields");
        check(ReceiptParser.parse("Totale\n20,00").total==20,"next line");
        System.out.println("Receipt parser tests OK");
    }
}
