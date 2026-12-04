/*******************************************************************************
** @file       BluetoothLink.cpp
** @author     Sujan Dumaru
** @copyright  The Open-Agriculture Developers
*******************************************************************************/
#include "BluetoothLink.hpp"

#include <fcntl.h>
#include <sys/socket.h>
#include <unistd.h>
#include <csignal>

constexpr const char *JAVA_CLASS = "org/openagriculture/agisovt/BluetoothLink";

int BluetoothLink::reserved = -1;
String BluetoothLink::address;

std::string BluetoothLink::reserve()
{
	// So a dropped link fails the driver's writes with EPIPE instead of killing the app
	std::signal(SIGPIPE, SIG_IGN);
	reserved = ::open("/dev/null", O_RDWR | O_CLOEXEC);
	return "fd:" + std::to_string(reserved);
}

void BluetoothLink::connect()
{
	int ends[2] = { -1, -1 };
	if (0 != socketpair(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0, ends))
	{
		return; // The driver then opens /dev/null, reads end of file and reports a lost connection
	}
	dup3(ends[1], reserved, O_CLOEXEC);
	::close(ends[1]);

	// Called from open() on the message thread, which is the Java main thread: FindClass on other native threads only sees system classes
	auto *env = getEnv();
	LocalRef<jclass> link(env->FindClass(JAVA_CLASS));
	env->CallStaticVoidMethod(link.get(), env->GetStaticMethodID(link.get(), "connect", "(Landroid/content/Context;Ljava/lang/String;I)V"), getAppContext().get(), javaString(address).get(), ends[0]);
}

void BluetoothLink::release()
{
	const int nullDevice = ::open("/dev/null", O_RDWR | O_CLOEXEC);
	dup3(nullDevice, reserved, O_CLOEXEC);
	::close(nullDevice);
}

StringArray BluetoothLink::paired_devices()
{
	auto *env = getEnv();
	LocalRef<jclass> link(env->FindClass(JAVA_CLASS));
	LocalRef<jobjectArray> devices(static_cast<jobjectArray>(env->CallStaticObjectMethod(link.get(), env->GetStaticMethodID(link.get(), "pairedDevices", "(Landroid/content/Context;)[Ljava/lang/String;"), getAppContext().get())));

	StringArray result;
	for (jsize i = 0; i < env->GetArrayLength(devices.get()); i++)
	{
		LocalRef<jstring> device(static_cast<jstring>(env->GetObjectArrayElement(devices.get(), i)));
		result.add(juceString(device.get()));
	}
	return result;
}

void BluetoothLink::set_address(const String &newAddress)
{
	address = newAddress;
}

String BluetoothLink::get_address()
{
	return address;
}
