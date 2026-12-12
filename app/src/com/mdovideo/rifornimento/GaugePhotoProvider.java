package com.mdovideo.rifornimento;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
public final class GaugePhotoProvider extends ContentProvider {
    static final String AUTH="com.mdovideo.rifornimento.fluidpreview.gaugephoto";
    static final Uri URI=Uri.parse("content://"+AUTH+"/capture.jpg");
    static final Uri RECEIPT_URI=Uri.parse("content://"+AUTH+"/receipt.jpg");
    static File file(android.content.Context c){return new File(c.getCacheDir(),"gauge-capture.jpg");}
    static File receiptFile(android.content.Context c){return new File(c.getCacheDir(),"receipt-capture.jpg");}
    @Override public boolean onCreate(){return true;}
    private File checked(Uri uri)throws FileNotFoundException{
        if(RECEIPT_URI.equals(uri))return receiptFile(getContext());
        if(!URI.equals(uri))throw new FileNotFoundException("Invalid capture URI");
        return file(getContext());
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        return ParcelFileDescriptor.open(checked(uri),ParcelFileDescriptor.parseMode(mode));
    }
    @Override public String getType(Uri uri){return URI.equals(uri)||RECEIPT_URI.equals(uri)?"image/jpeg":null;}
    @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
        if(!URI.equals(uri)&&!RECEIPT_URI.equals(uri))return null;
        String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor c=new MatrixCursor(columns);Object[] row=new Object[columns.length];
        for(int i=0;i<columns.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=RECEIPT_URI.equals(uri)?"receipt.jpg":"capture.jpg";else if(OpenableColumns.SIZE.equals(columns[i]))row[i]=(RECEIPT_URI.equals(uri)?receiptFile(getContext()):file(getContext())).length();}
        c.addRow(row);return c;
    }
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
