package com.example.buildpro.service;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.buildpro.model.Address;
import com.example.buildpro.model.User;
import com.example.buildpro.repository.AddressRepository;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class AddressService {

    private final AddressRepository addressRepository;

    public AddressService(AddressRepository addressRepository) {
        this.addressRepository = addressRepository;
    }

    public List<Address> getUserAddresses(User user) {
        Long userId = user != null ? user.getId() : null;
        List<Address> addresses = addressRepository.findByUser(user);
        log.info("Log_ID: {}, User : {}, message: {}", "AddressService200", userId, "User_Addresses_Fetched_Count_" + addresses.size());
        return addresses;
    }

    @org.springframework.transaction.annotation.Transactional
    public Address createAddress(User user, Address address) {
        Long userId = user != null ? user.getId() : null;
        address.setUser(user);

        // If this is the first address, set it as default
        if (addressRepository.findByUser(user).isEmpty()) {
            address.setIsDefault(true);
        } else if (address.getIsDefault()) {
            // New one is default, reset others
        }

        Address savedAddress = addressRepository.save(address);

        if (savedAddress.getIsDefault()) {
            addressRepository.removeDefaultStatus(user, savedAddress.getId());
        }

        log.info("Log_ID: {}, User : {}, message: {}", "AddressService201", userId, "Address_Created_ID_" + savedAddress.getId());
        return savedAddress;
    }

    @org.springframework.transaction.annotation.Transactional
    public Address updateAddress(Long addressId, User user, Address addressDetails) {
        Optional<Address> addressOpt = addressRepository.findByIdAndUser(addressId, user);
        if (addressOpt.isPresent()) {
            Address address = addressOpt.get();
            address.setName(addressDetails.getName());
            address.setPhone(addressDetails.getPhone());
            address.setAddressLine1(addressDetails.getAddressLine1());
            address.setAddressLine2(addressDetails.getAddressLine2());
            address.setCity(addressDetails.getCity());
            address.setState(addressDetails.getState());
            address.setPostalCode(addressDetails.getPostalCode());
            address.setCountry(addressDetails.getCountry());

            boolean wasDefault = address.getIsDefault();
            address.setIsDefault(addressDetails.getIsDefault());

            Address savedAddress = addressRepository.save(address);

            // If setting as default, remove default from other addresses
            if (savedAddress.getIsDefault()) {
                addressRepository.removeDefaultStatus(user, savedAddress.getId());
            } else if (wasDefault) {
                // It WAS default, now it's not. We must ensure there is SOME default.
                // Pick another one.
                Address newDefault = addressRepository.findFirstByUserOrderByIdAsc(user);
                if (newDefault != null && !newDefault.getId().equals(savedAddress.getId())) {
                    newDefault.setIsDefault(true);
                    addressRepository.save(newDefault);
                }
            }

            log.info("Log_ID: {}, Address : {}, message: {}", "AddressService200", addressId, "Address_Updated_Successfully");
            return savedAddress;
        }
        log.warn("Log_ID: {}, Address : {}, message: {}", "AddressService404", addressId, "Address_Not_Found_For_Update");
        return null;
    }

    @org.springframework.transaction.annotation.Transactional
    public boolean deleteAddress(Long addressId, User user) {
        Optional<Address> addressOpt = addressRepository.findByIdAndUser(addressId, user);
        if (addressOpt.isPresent()) {
            Address address = addressOpt.get();
            boolean wasDefault = address.getIsDefault();

            addressRepository.delete(address);

            // If deleting default address, set another address as default
            if (wasDefault) {
                Address newDefault = addressRepository.findFirstByUserOrderByIdAsc(user);
                if (newDefault != null) {
                    newDefault.setIsDefault(true);
                    addressRepository.save(newDefault);
                }
            }
            log.info("Log_ID: {}, Address : {}, message: {}", "AddressService200", addressId, "Address_Deleted_Successfully");
            return true;
        }
        log.warn("Log_ID: {}, Address : {}, message: {}", "AddressService404", addressId, "Address_Not_Found_For_Delete");
        return false;
    }

    public Address getDefaultAddress(User user) {
        Long userId = user != null ? user.getId() : null;
        List<Address> defaultAddresses = addressRepository.findByUserAndIsDefaultTrue(user);
        if (defaultAddresses.isEmpty()) {
            log.warn("Log_ID: {}, User : {}, message: {}", "AddressService404", userId, "Default_Address_Not_Found");
            return null;
        }
        log.info("Log_ID: {}, User : {}, message: {}", "AddressService200", userId, "Default_Address_Retrieved");
        return defaultAddresses.get(0);
    }

    // stable efficient query
}