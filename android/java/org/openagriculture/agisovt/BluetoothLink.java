/*******************************************************************************
** @file       BluetoothLink.java
** @author     Sujan Dumaru
** @copyright  The Open-Agriculture Developers
*******************************************************************************/
package org.openagriculture.agisovt;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.util.Log;

import java.io.Closeable;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.UUID;

// Apps get no native Bluetooth sockets on Android, so this carries the AX141150 byte stream between a
// BluetoothSocket and the driver's end of a socket pair, one pair and one connection per driver open().
public final class BluetoothLink
{
    private static final String TAG = "AgIsoVT";
    private static final UUID SERIAL_PORT_PROFILE = UUID.fromString ("00001101-0000-1000-8000-00805F9B34FB");

    // "name\naddress" for each paired device
    public static String[] pairedDevices (Context context)
    {
        ArrayList<String> devices = new ArrayList<>();
        try
        {
            BluetoothAdapter adapter = context.getSystemService (BluetoothManager.class).getAdapter();
            if (adapter != null)
                for (BluetoothDevice device : adapter.getBondedDevices())
                    devices.add (device.getName() + "\n" + device.getAddress());
        }
        catch (SecurityException e)
        {
            Log.w (TAG, "No Bluetooth permission: " + e);
        }
        return devices.toArray (new String[0]);
    }

    // Takes ownership of driverEnd. What the driver writes waits in the socket pair until the device is connected.
    public static void connect (Context context, String address, int driverEnd)
    {
        ParcelFileDescriptor driver = ParcelFileDescriptor.adoptFd (driverEnd);
        BluetoothAdapter adapter = context.getSystemService (BluetoothManager.class).getAdapter();
        new Thread (() -> link (adapter, address, driver), "AX141150 from device").start();
    }

    // Ends both sides when either one ends, so the driver sees a dropped Bluetooth link as a lost connection
    private static void link (BluetoothAdapter adapter, String address, ParcelFileDescriptor driver)
    {
        BluetoothSocket device = null;
        Thread toDevice = null;
        try
        {
            device = adapter.getRemoteDevice (address).createRfcommSocketToServiceRecord (SERIAL_PORT_PROFILE);
            device.connect();
            Log.i (TAG, "Connected to " + address);

            InputStream fromDriver = new FileInputStream (driver.getFileDescriptor());
            OutputStream deviceOutput = device.getOutputStream();
            BluetoothSocket connected = device;
            toDevice = new Thread (() ->
            {
                copy (fromDriver, deviceOutput);
                close (connected); // Wakes the device read below
            }, "AX141150 to device");
            toDevice.start();

            copy (device.getInputStream(), new FileOutputStream (driver.getFileDescriptor()));
        }
        catch (IOException | RuntimeException e) // RuntimeException: no adapter, no permission, or no valid address selected
        {
            Log.w (TAG, "Bluetooth link to " + address + ": " + e);
        }

        close (device);
        try
        {
            // Wakes the driver read in toDevice, which closing alone would not
            Os.shutdown (driver.getFileDescriptor(), OsConstants.SHUT_RDWR);
            if (toDevice != null)
                toDevice.join();
        }
        catch (ErrnoException | InterruptedException e)
        {
            Log.w (TAG, "Ending the Bluetooth link: " + e);
        }
        close (driver);
    }

    private static void copy (InputStream from, OutputStream to)
    {
        byte[] buffer = new byte[1024];
        try
        {
            for (int count; (count = from.read (buffer)) > 0;)
                to.write (buffer, 0, count);
        }
        catch (IOException e)
        {
            Log.i (TAG, "Bluetooth link closed: " + e);
        }
    }

    private static void close (Closeable closing)
    {
        try
        {
            if (closing != null)
                closing.close();
        }
        catch (IOException e)
        {
            Log.w (TAG, "Closing: " + e);
        }
    }
}
