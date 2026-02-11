package com.example.theparkingapp;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.parse.GetCallback;
import com.parse.ParseException;
import com.parse.ParseFile;
import com.parse.ParseQuery;

import java.util.List;

public class LotsAdapter extends RecyclerView.Adapter<LotsAdapter.ViewHolder> {
    private String TAG = "Lot";
    private Context context;
    private List <ParkingLot> parkingLots;

    public LotsAdapter(Context context,List<ParkingLot> parkingLots)
    {
        this.context=context;
        this.parkingLots=parkingLots;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view=LayoutInflater.from(context).inflate(R.layout.item_selection,parent,false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ParkingLot parkingLot= parkingLots.get(position);
        holder.bind(parkingLot);
    }

    @Override
    public int getItemCount()
    {
        return parkingLots.size();
    }

    public void clear() {
        parkingLots.clear();
        notifyDataSetChanged();
    }

    public void addAll(List<ParkingLot> list)
    {
        parkingLots.addAll(list);
        notifyDataSetChanged();
    }

    public class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvLotName;
        TextView tvFreeSpace;
        Button btnDirection;
        ImageView ivThumb;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvLotName=itemView.findViewById(R.id.tvLotName);
            tvFreeSpace=itemView.findViewById(R.id.tvFreeSpace);
            btnDirection=itemView.findViewById(R.id.btnDirection);
            ivThumb=itemView.findViewById(R.id.ivThumb);
        }

        public void bind(ParkingLot parkingLot) {
            tvLotName.setText(parkingLot.getKeyLotName());
            tvFreeSpace.setText(String.valueOf(parkingLot.getKeyFreeSpace())+" Available Spaces");

            ParseFile image = parkingLot.getImage();
            if (image != null){
                String URL = image.getUrl();
                Glide.with(context).load(URL).into(ivThumb);
            }

            btnDirection.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    findAndNavigateToSpace(parkingLot);
                }
            });
        }

        private void findAndNavigateToSpace(ParkingLot parkingLot) {
            // 1. Query for an available space in THIS SPECIFIC LOT
            ParseQuery<ParkingSpace> query = ParseQuery.getQuery(ParkingSpace.class);
            query.whereEqualTo(ParkingSpace.KEY_LOT_NUMBER, parkingLot.getKeyLotNumber());
            query.whereEqualTo(ParkingSpace.KEY_SPACE_STATUS, 1); // 1 = available
            query.addAscendingOrder(ParkingSpace.KEY_SPACE_DISTANCE);

            query.getFirstInBackground(new GetCallback<ParkingSpace>() {
                @Override
                public void done(ParkingSpace space, ParseException e) {
                    if (e == null && space != null) {
                        // Found a space!
                        Log.i(TAG, "Found space: " + space.getSpaceNumber() + " in lot: " + parkingLot.getKeyLotName());
                        
                        // 2. Mark space as taken
                        space.setSpaceStatus(0);
                        space.saveInBackground();

                        // 3. Decrement lot count
                        decrementLotCount(parkingLot);

                        // 4. Navigate
                        String lat = String.valueOf(space.getSpaceLat());
                        String lon = String.valueOf(space.getSpaceLon());
                        Uri gmmIntentUri = Uri.parse("google.navigation:q="+lat+","+lon);
                        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                        mapIntent.setPackage("com.google.android.apps.maps");
                        
                        if (mapIntent.resolveActivity(context.getPackageManager()) != null) {
                            context.startActivity(mapIntent);
                        } else {
                            Toast.makeText(context, "Google Maps not installed", Toast.LENGTH_SHORT).show();
                        }

                    } else {
                        // No space found or error
                        Log.e(TAG, "Error finding space: " + (e != null ? e.getMessage() : "No space found"));
                        Toast.makeText(context, "No parking spots available in this lot!", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        private void decrementLotCount(ParkingLot parkingLot) {
            // Fetch fresh object to avoid conflicts, or just use the current one if we trust it's recent enough
            // For safety, let's use the one we have but reload if save fails? 
            // Better to just decrement what we have for UI responsiveness and save.
            int currentFree = parkingLot.getKeyFreeSpace();
            if (currentFree > 0) {
                parkingLot.setKeyFreeSpace(String.valueOf(currentFree - 1));
                parkingLot.saveInBackground();
                // Update UI immediately
                tvFreeSpace.setText((currentFree - 1) + " Available Spaces");
            }
        }
    }
}
