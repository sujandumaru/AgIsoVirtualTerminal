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

#include <JuceHeader.h>

/// @brief Android gives apps no native Bluetooth sockets, so org.openagriculture.agisovt.BluetoothLink
/// pumps the bytes between a Java BluetoothSocket and a socket pair that the AX141150 driver opens as "fd:N"
class BluetoothLink
{
public:
	/// @brief Creates the socket pair and starts the Java side, once per app run
	/// @returns The port to construct the AX141150 driver with
	static std::string start();

	/// @brief Returns "name\naddress" for each paired device, or nothing until the Bluetooth permission is granted
	static StringArray paired_devices();

	/// @brief Connects to the device with this address, and reconnects to it whenever the link drops
	static void connect(const String &newAddress);

	/// @brief Returns the address last passed to connect()
	static String get_address();

private:
	static String address;
};

#endif // BLUETOOTH_LINK_HPP
