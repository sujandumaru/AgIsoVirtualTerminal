//================================================================================================
/// @file BluetoothLink.hpp
///
/// @brief Connects the AX141150 driver to a paired Bluetooth device through the Android app's Java side
/// @author Sujan Dumaru
///
/// @copyright 2026 The Open-Agriculture Contributors
//================================================================================================
#ifndef BLUETOOTH_LINK_HPP
#define BLUETOOTH_LINK_HPP

#include "isobus/hardware_integration/axiomatic_ax141150_plugin.hpp"

#include <JuceHeader.h>

/// @brief Android gives apps no native Bluetooth sockets, so org.openagriculture.agisovt.BluetoothLink
/// pumps the bytes between a Java BluetoothSocket and a socket pair, which the AX141150 driver opens as "fd:N"
class BluetoothLink
{
public:
	/// @brief Reserves the descriptor N that each connection is handed to the driver in
	/// @returns The port to construct the AX141150 driver with
	static std::string reserve();

	/// @brief Puts the driver's end of a new socket pair in the reserved descriptor, and connects it to the selected device
	/// @returns true once connected, false if the device could not be reached
	static bool connect();

	/// @brief Points the reserved descriptor back at /dev/null once the driver has its own copy,
	/// so the driver closing its copy is what ends the connection
	static void release();

	/// @brief Returns "name\naddress" for each paired device, or nothing until the Bluetooth permission is granted
	static StringArray paired_devices();

	/// @brief Selects the device the next connect() connects to
	static void set_address(const String &newAddress);

	/// @brief Returns the selected device's address
	static String get_address();

private:
	static int reserved;
	static String address;
};

/// @brief The AX141150 driver with a new Bluetooth connection on every open(), so a dropped link closes it like a lost serial port
class BluetoothAX141150Plugin : public isobus::AX141150Plugin
{
public:
	BluetoothAX141150Plugin() :
	  AX141150Plugin(BluetoothLink::reserve())
	{
	}

	void open() override
	{
		// ponytail: blocks the message thread until the device answers or the Bluetooth page timeout (about 5 s) ends; connect off the message thread if that freeze matters
		if (BluetoothLink::connect())
		{
			AX141150Plugin::open();
		}
		BluetoothLink::release();
	}
};

#endif // BLUETOOTH_LINK_HPP
