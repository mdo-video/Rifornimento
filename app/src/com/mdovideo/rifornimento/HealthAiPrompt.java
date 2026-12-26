package com.mdovideo.rifornimento;

/** The shared MDO AI provider accepts at most 4000 characters. Never add personal identifiers. */
final class HealthAiPrompt {
    static final int LIMIT=4000;
    private static final String INSTRUCTIONS="Rispondi in italiano, in modo breve e chiaro. Usa soltanto le osservazioni OBD seguenti. Separa dati osservati, ipotesi e controlli da far verificare a un professionista. Non inventare codici DTC, componenti guasti o dati mancanti. Non dichiarare che l'auto sia sicura, non suggerire di ignorare spie, modificare centralina o effettuare riparazioni. Le soglie sono indicative, le spie e il manuale hanno priorità.\n\n";
    static String build(String report){
        if(report==null)report="";
        int max=LIMIT-INSTRUCTIONS.length();
        if(report.length()>max){
            int end=report.lastIndexOf('\n',max-1);
            report=report.substring(0,end>0?end:max);
        }
        return INSTRUCTIONS+report;
    }
}
