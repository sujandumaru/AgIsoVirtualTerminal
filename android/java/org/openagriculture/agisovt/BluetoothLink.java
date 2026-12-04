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
import android.util.Log;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.UUID;

// Apps get no native Bluetooth sockets on Android, so this carries the AX141150 byte stream between a
// BluetoothSocket and the native driver's end of a socket pair, reconnecting whenever the link drops.
public final class BluetoothLink
{
    private static final String TAG = "AgIsoVT";
    private static final UUID SERIAL_PORT_PROFILE = UUID.fromString ("00001101-0000-1000-8000-00805F9B34FB");
    private static final int RECONNECT_DELAY_MS = 2000;

    private static BluetoothAdapter adapter;
    private static volatile String address;
    private static volatile BluetoothSocket socket;

    // Takes ownership of driverEnd, the end of the socket pair the native driver does not use
    public static void start (Context context, int driverEnd)
    {
        adapter = context.getSystemService (BluetoothManager.class).getAdapter();
        ParcelFileDescriptor driver = ParcelFileDescriptor.adoptFd (driverEnd);
        FileInputStream fromDriver = new FileInputStream (driver.getFileDescriptor());
        FileOutputStream toDriver = new FileOutputStream (driver.getFileDescriptor());
        new Thread (() -> forwardToDevice (fromDriver), "AX141150 to device").start();
        new Thread (() -> keepConnected (toDriver), "AX141150 from device").start();
    }

    // "name\naddress" for each paired device
    public static String[] pairedDevices()
    {
        ArrayList<String> devices = new ArrayList<>();
        try
        {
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

    public static void connect (String newAddress)
    {
        address = newAddress;
        closeSocket();
    }

    private static void forwardToDevice (InputStream fromDriver)
    {
        byte[] buffer = new byte[1024];
        try
        {
            for (int count; (count = fromDriver.read (buffer)) > 0;)
            {
                BluetoothSocket current = socket;

                // Dropped while disconnected, so a reconnect never delivers stale commands to the converter
                if (current == null)
                    continue;

                try
                {
                    current.getOutputStream().write (buffer, 0, count);
                }
                catch (IOException e)
                {
                    closeSocket();
                }
            }
        }
        catch (IOException e)
        {
            Log.e (TAG, "Driver link closed: " + e);
        }
    }

    private static void keepConnected (OutputStream toDriver)
    {
        byte[] buffer = new byte[1024];
        while (true)
        {
            String target = address;
            if (target != null && adapter != null)
            {
                BluetoothSocket connecting = null;
                try
                {
                    connecting = adapter.getRemoteDevice (target).createRfcommSocketToServiceRecord (SERIAL_PORT_PROFILE);
                    connecting.connect();
                    socket = connecting;

                    if (target.equals (address))
                    {
                        Log.i (TAG, "Connected to " + target);
                        InputStream fromDevice = connecting.getInputStream();
                        for (int count; (count = fromDevice.read (buffer)) > 0;)
                            toDriver.write (buffer, 0, count);
                    }
                }
                catch (IOException | SecurityException | IllegalArgumentException e)
                {
                    Log.w (TAG, "Bluetooth link to " + target + ": " + e);
                }
                socket = null;
                close (connecting);

                if (! target.equals (address))
                    continue;
            }

            try
            {
                Thread.sleep (RECONNECT_DELAY_MS);
            }
            catch (InterruptedException e)
            {
                return;
            }
        }
    }

    private static void closeSocket()
    {
        BluetoothSocket current = socket;
        socket = null;
        close (current);
    }

    private static void close (BluetoothSocket closing)
    {
        try
        {
            if (closing != null)
                closing.close();
        }
        catch (IOException e)
        {
            Log.w (TAG, "Closing the Bluetooth socket: " + e);
        }
    }
}
